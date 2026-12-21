"""Java 1.16.1 single-player test launch using the owner's local installation.

Only ensure_logging() downloads anything. No launcher profiles, accounts,
login credentials, launch commands or personal UUIDs are read.
"""

import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import sys
from urllib.request import urlopen
from zipfile import ZipFile


LOG4J_VERSION = "2.22.1"
_LOG4J_SHA256 = {
    "log4j-api": "5d7beae7ff15d8516d6517121d7f12a79a6ac180df64b5fcec55d5be21056e53",
    "log4j-core": "46dccecac556623d8e2ce8648496824a82951d139062a4e61148aff1a25ed18d",
}
_OS = {"win32": "windows", "darwin": "osx", "linux": "linux"}.get(sys.platform)


def _logging_path(name):
    return f"org/apache/logging/log4j/{name}/{LOG4J_VERSION}/{name}-{LOG4J_VERSION}.jar"


def _checked(path, expected, algorithm="sha1"):
    if not path.is_file():
        raise FileNotFoundError(f"缺少文件，请检查本机 1.16.1 安装或重新构建实例：{path}")
    if hashlib.new(algorithm, path.read_bytes()).hexdigest() != expected:
        raise ValueError(f"文件校验失败，请检查本机安装：{path}")
    return path


def ensure_logging(game: Path) -> None:
    """Fetch only missing, pinned Log4j jars. Never replace an existing file."""
    for name, digest in _LOG4J_SHA256.items():
        rel = _logging_path(name)
        path = game / "libraries" / rel
        if not path.exists():
            for repo in ("https://libraries.minecraft.net/", "https://repo.maven.apache.org/maven2/"):
                try:
                    with urlopen(repo + rel, timeout=20) as response:
                        if not response.geturl().startswith("https://"):
                            continue
                        data = response.read(4 * 1024 * 1024)
                    if hashlib.sha256(data).hexdigest() == digest:
                        break
                except OSError:
                    continue
            else:
                raise RuntimeError(f"无法取得校验通过的依赖，请手动安装 {rel}")
            path.parent.mkdir(parents=True, exist_ok=True)
            try:
                with path.open("xb") as output:
                    output.write(data)
            except FileExistsError:
                pass
        _checked(path, digest, "sha256")


def _version(game):
    source = game / "versions" / "1.16.1" / "1.16.1.json"
    version = json.loads(source.read_text(encoding="utf-8-sig"))
    if version.get("id") != "1.16.1" or version.get("inheritsFrom") or not _OS:
        raise ValueError("需要本机 Java 版 1.16.1 原版安装及受支持的桌面平台。")
    return version


def _libraries(version):
    # 1.16.1 has mutually exclusive LWJGL versions for macOS and other OSes.
    for lib in version["libraries"]:
        allowed = "rules" not in lib
        for rule in lib.get("rules", []):
            if rule.get("os", {}).get("name", _OS) == _OS:
                allowed = rule["action"] == "allow"
        if allowed and not lib["name"].startswith("org.apache.logging.log4j:"):
            yield lib


def _library(game, artifact):
    root = (game / "libraries").resolve()
    path = (root / artifact["path"]).resolve()
    if root not in path.parents or path.suffix != ".jar" or os.pathsep in str(path):
        raise ValueError(f"不支持的依赖路径：{path}")
    return _checked(path, artifact["sha1"])


def vanilla_classpath(game: Path) -> str:
    """Return dependency jars only. The caller supplies the remapped client."""
    game = game.resolve()
    jars = [_library(game, lib["downloads"]["artifact"])
            for lib in _libraries(_version(game)) if not lib.get("natives")]
    for name, digest in _LOG4J_SHA256.items():
        jars.append(_checked(game / "libraries" / _logging_path(name), digest, "sha256"))
    return os.pathsep.join(map(str, dict.fromkeys(jars)))


def _natives(game, profile, version):
    dest = profile / "ssg-natives"
    dest.mkdir(exist_ok=True)
    if dest.resolve().parent != profile:
        raise ValueError("原生库目录必须位于独立实例中。")
    found = False
    for lib in _libraries(version):
        classifier = lib.get("natives", {}).get(_OS)
        if not classifier:
            continue
        meta = lib["downloads"]["classifiers"][classifier]
        with ZipFile(_library(game, meta)) as jar:
            for name in jar.namelist():
                if not re.fullmatch(r"[\w.-]+\.(dll|so|dylib|jnilib)", name, re.I):
                    continue
                destfile = dest / name
                content = jar.read(name)
                if destfile.exists():
                    if destfile.is_symlink() or destfile.read_bytes() != content:
                        raise ValueError(f"原生库冲突：{destfile}")
                else:
                    with destfile.open("xb") as output:
                        output.write(content)
                found = True
    if not found:
        raise FileNotFoundError("未找到当前系统的 1.16.1 原生库。")
    return dest


def _assets(game, version):
    index = version["assetIndex"]
    if index["id"] != "1.16":
        raise ValueError("缺少 1.16 资源索引。")
    root = game / "assets"
    path = _checked(root / "indexes/1.16.json", index["sha1"])
    for key, entry in json.loads(path.read_bytes())["objects"].items():
        h = entry["hash"]
        item = root / "objects" / h[:2] / h
        if not item.is_file() or item.stat().st_size != entry["size"]:
            raise FileNotFoundError(f"缺少或损坏的资源 {key}，请用启动器补全原版 1.16.1。")
    return root


def launch(game: Path, profile: Path, java: str) -> subprocess.Popen:
    """Start the isolated, visible game window. Only the JVM console is hidden."""
    game, profile = game.resolve(), profile.resolve()
    client = profile / (profile.name + ".jar")
    if profile in {game, game / "versions/1.16.1"} or os.pathsep in str(profile):
        raise ValueError("请指定单独构建的速通实例。")
    if not client.is_file():
        raise FileNotFoundError(f"请先构建实例：{client}")
    with ZipFile(client) as jar:
        if "tas/T.class" not in jar.namelist():
            raise ValueError("该实例没有速通控制器。")
    version = _version(game)
    cp = str(client) + os.pathsep + vanilla_classpath(game)
    assets = _assets(game, version)
    natives = _natives(game, profile, version)
    args = [
        java, "-Xms640m", "-Xmx2800m", "-XX:ActiveProcessorCount=8",
        "--enable-native-access=ALL-UNNAMED", "-Dlog4j2.formatMsgNoLookups=true",
        "-Djava.library.path=" + str(natives),
    ]
    if _OS == "osx":
        args.append("-XstartOnFirstThread")
    # The 1.16.1 parser requires this dummy field even for local play.
    # Leave --uuid unset so the client derives it from the fixed test name.
    args.extend([
        "-cp", cp, "net.minecraft.client.main.Main",
        "--version", "1.16.1", "--gameDir", str(profile),
        "--assetsDir", str(assets), "--assetIndex", version["assetIndex"]["id"],
        "--username", "SSGRunner", "--accessToken", "0", "--userType", "legacy",
        "--disableMultiplayer", "--disableChat", "--width", "1280", "--height", "720",
    ])
    # Do not forward the calling AI's credentials or inherited JVM options.
    keep = {
        "PATH", "PATHEXT", "SYSTEMROOT", "WINDIR", "SYSTEMDRIVE", "COMSPEC",
        "USERPROFILE", "APPDATA", "LOCALAPPDATA", "TEMP", "TMP", "TMPDIR",
        "HOME", "LANG", "LC_ALL", "LC_CTYPE", "DISPLAY", "WAYLAND_DISPLAY",
        "XAUTHORITY", "XDG_RUNTIME_DIR", "DBUS_SESSION_BUS_ADDRESS", "PULSE_SERVER",
    }
    env = {k: v for k, v in os.environ.items() if k.upper() in keep}
    with (profile / "launcher.log").open("ab") as log:
        return subprocess.Popen(
            args, cwd=profile, env=env, stdin=subprocess.DEVNULL, stdout=log,
            stderr=subprocess.STDOUT, creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0),
        )
