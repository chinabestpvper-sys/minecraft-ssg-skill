#!/usr/bin/env python3
"""Local CLI for the dedicated 1.16.1-SSG single-player profile."""
import argparse
from contextlib import contextmanager
import json
import os
from pathlib import Path
import re
import secrets
import shutil
import subprocess
import sys
import time

from controller import build_profile as build, localplay, remap


def output(**data):
    print(json.dumps(data, ensure_ascii=False), flush=True)


def default_game():
    if sys.platform == "win32":
        return Path(os.environ["APPDATA"]) / ".minecraft"
    if sys.platform == "darwin":
        return Path.home() / "Library/Application Support/minecraft"
    return Path.home() / ".minecraft"


def jdk(home):
    files = []
    for tool in ("java", "javac"):
        search = str(home / "bin") if home else None
        path = shutil.which(tool, path=search)
        if not path:
            raise ValueError("需要 JDK 17 或以上版本，可用 --jdk 指定 JDK 根目录。")
        r = subprocess.run([path, "-version"], capture_output=True, check=True)
        version = re.search(rb'(?:version "|javac )(\d+)', r.stderr + r.stdout)
        if not version or int(version[1]) < 17:
            raise ValueError("java 和 javac 都必须为 17 或更高版本。")
        files.append(path)
    return files


@contextmanager
def exclusive(path):
    """Coordinate CLI writers and check the JVM's lifetime lock."""
    with path.open("a+b") as handle:
        handle.seek(0)
        try:
            if os.name == "nt":
                import msvcrt
                msvcrt.locking(handle.fileno(), msvcrt.LK_NBLCK, 1)
            else:
                import fcntl
                fcntl.lockf(handle.fileno(), fcntl.LOCK_EX | fcntl.LOCK_NB)
        except OSError as error:
            raise RuntimeError("专用实例或控制命令正在运行。请先用 status 查看。") from error
        yield


def busy(profile):
    try:
        with exclusive(profile / ".ssg.lock"):
            return False
    except RuntimeError:
        return True


def request(path):
    if not path.exists():
        return None
    fields = path.read_text(encoding="ascii").split()
    if (len(fields) not in (4, 5, 6) or not re.fullmatch("[a-f0-9]{32}", fields[0])
            or (len(fields) == 6 and fields[5] != "realtime")
            or (len(fields) >= 5 and fields[4] not in ("clean", "keep"))):
        raise ValueError("无效的控制请求。")
    return dict(session=fields[0], mode=fields[1], limit=int(fields[2]), created=int(fields[3]))


def status(profile):
    build.check_profile(profile)
    pending = request(profile / "run.request")
    live = busy(profile)
    if pending:
        expired = time.time() - pending["created"] > 600
        return dict(state="expired" if expired else "pending", connected=live, **pending)
    path = profile / "status.json"
    info = json.loads(path.read_text(encoding="utf-8")) if path.exists() else {"state": "idle"}
    info["connected"] = live
    if info["state"] == "finished":
        info["stage"] = "home"
    if info["state"] not in ("finished", "stopped", "failed", "idle"):
        age = time.time() - info["updated_ms"] / 1000
        if not live or age > 15:
            info["last_state"] = info["state"]
            info["state"] = "disconnected" if not live else "no_heartbeat"
    return info


def stop(profile):
    with exclusive(profile / ".cli.lock"):
        path = profile / "run.request"
        pending = request(path)
        if pending:
            # The JVM checks this marker even if it wins the rename race.
            (profile / ("stop-" + pending["session"])).touch()
            try:
                path.replace(profile / "cancelled.request")
                output(state="cancelled", session=pending["session"])
                return
            except FileNotFoundError:
                pass
        last = request(profile / "last.request")
        if last and busy(profile):
            info = status(profile)
            if info.get("session") == last["session"] and info["state"] in ("finished", "failed", "stopped"):
                output(**info)
                return
            (profile / ("stop-" + last["session"])).touch()
            output(state="stop_requested", session=last["session"])
        else:
            output(state="idle")


def submit(profile, args):
    token = secrets.token_hex(16)
    tmp = profile / "request.tmp"
    policy = "keep" if args.keep_failed else "clean"
    driver = " realtime" if args.realtime else ""
    tmp.write_text(f"{token} {args.mode} {args.attempts} {int(time.time())} {policy}{driver}\n", encoding="ascii")
    tmp.replace(profile / "run.request")
    return token


def main():
    parser = argparse.ArgumentParser(description="我的世界速通Skill · 本地单人控制器")
    actions = parser.add_subparsers(dest="action", required=True)
    for action, description in [
        ("doctor", "检查原版、JDK 和实例，不启动游戏"),
        ("build", "构建独立 1.16.1-SSG 实例"),
        ("start", "用本地单人测试身份启动独立实例，需要时先构建"),
        ("arm", "准备一次性请求，随后用自己的启动器打开独立实例"),
        ("status", "读取游戏回报的 JSON 状态"),
        ("stop", "取消待执行请求，或松开按键并交还玩家"),
    ]:
        sub = actions.add_parser(action, help=description)
        sub.add_argument("--game", type=Path, default=default_game(), help=".minecraft 根目录")
        sub.add_argument("--instances", type=Path, help="独立实例的父目录，默认使用游戏 versions")
        if action not in ("status", "stop"):
            sub.add_argument("--jdk", type=Path, help="含 bin/java 与 bin/javac 的 JDK 目录")
        if action in ("start", "arm"):
            sub.add_argument("--mode", choices=["natural", "demo"], default="natural",
                             help="自然规则或演示局（珍珠和线加权、预设龙航线）")
            sub.add_argument("--realtime", action="store_true", help="按实测位置和实体动作控制高桥一箭，需要 --mode demo")
            sub.add_argument("--keep-failed", action="store_true", help="保留本次失败存档，默认自动清理")
            sub.add_argument("--attempts", type=int, default=1, help="总局数上限 1 到 100，成功即停")
    args = parser.parse_args()
    if getattr(args, "realtime", False) and args.mode != "demo":
        parser.error("实时控制当前只支持演示航线，请明确指定 --mode demo。")
    game = args.game.expanduser().resolve()
    profile = (args.instances or game / "versions").expanduser().resolve() / build.PROFILE
    if args.action in ("status", "stop"):
        if not profile.exists():
            output(state="not_built", connected=False)
            return
        build.check_profile(profile)
        if args.action == "status":
            output(**status(profile))
        else:
            stop(profile)
        return
    if not 1 <= getattr(args, "attempts", 1) <= 100:
        parser.error("--attempts 必须在 1 与 100 之间。")
    java, javac = jdk(args.jdk)
    if not remap._matches(game / "versions/1.16.1/1.16.1.jar", remap.CLIENT):
        raise ValueError("未找到未修改的 Java 1.16.1 客户端，请先通过自己的启动器安装并运行一次。")
    version = localplay._version(game)
    if args.action == "doctor":
        localplay._assets(game, version)
        for lib in localplay._libraries(version):
            native = lib.get("natives", {}).get(localplay._OS)
            if native:
                localplay._library(game, lib["downloads"]["classifiers"][native])
            else:
                localplay._library(game, lib["downloads"]["artifact"])
        if profile.exists():
            build.check_profile(profile)
        output(state="ok", java=java, javac=javac, profile=str(profile),
               built=(profile / "build.json").exists(), client="1.16.1", assets="ok")
        return

    build.check_profile(profile, create=True)
    with exclusive(profile / ".cli.lock"):
        if busy(profile):
            raise ValueError("专用实例已打开。请先检查 status，再正常保存并关闭专用窗口。")
        pending = request(profile / "run.request")
        if pending and time.time() - pending["created"] <= 600:
            raise ValueError("已经有待执行的请求。用 status 检查，或用 stop 取消。")
        if args.action == "build" or not (profile / "build.json").exists():
            build.build(game, profile, java, javac)
        build.check_build(profile)
        if args.action == "build":
            output(state="built", profile=str(profile))
            return
        token = submit(profile, args)
        if args.action == "arm":
            output(state="armed", session=token, profile=str(profile), expires_seconds=600)
            return
        try:
            process = localplay.launch(game, profile, java)
        except BaseException:
            path = profile / "run.request"
            if path.exists():
                path.replace(profile / "cancelled.request")
            raise
        output(state="launching", pid=process.pid, session=token, mode=args.mode,
               limit=args.attempts, profile=str(profile))


if __name__ == "__main__":
    if sys.version_info < (3, 9):
        sys.exit("Python 3.9+ required")
    if hasattr(sys.stdout, "reconfigure") and not sys.stdout.isatty():
        sys.stdout.reconfigure(encoding="utf-8")
    try:
        main()
    except (ValueError, OSError, RuntimeError, KeyError, subprocess.CalledProcessError) as exc:
        output(state="error", message=str(exc))
        sys.exit(2)
