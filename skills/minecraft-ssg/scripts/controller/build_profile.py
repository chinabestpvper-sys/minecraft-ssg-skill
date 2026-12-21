"""Build only inside a dedicated version directory. Never package the user's game for distribution."""
import hashlib
import json
import os
from pathlib import Path
import subprocess
import tempfile
from zipfile import ZipFile, ZIP_DEFLATED, ZipInfo

from . import remap, localplay


ROOT = Path(__file__).resolve().parent
PROFILE = "1.16.1-SSG"
MARK = "minecraft-ssg/v1"
PACK = "SSG-barter.zip"
OPTIONS = """version:2567
autoJump:false
enableVsync:false
bobView:false
toggleCrouch:false
toggleSprint:false
fov:0.65
renderDistance:9
guiScale:3
maxFps:120
graphicsMode:0
ao:0
lang:zh_cn
pauseOnLostFocus:true
mipmapLevels:4
tutorialStep:none
rawMouseInput:false
soundCategory_music:0.0
"""


def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def source_id():
    h = hashlib.sha256()
    for p in sorted([*ROOT.glob("*.py"), *ROOT.glob("build/*.java"), *ROOT.glob("src/tas/*.java")]):
        h.update(p.name.encode())
        h.update(p.read_bytes().replace(b"\r\n", b"\n"))
    return h.hexdigest()


def check_profile(profile, create=False):
    if profile.name != PROFILE or profile.is_symlink() or profile.resolve() != profile:
        raise ValueError("仅允许独立的 1.16.1-SSG 目录。")
    marker = profile / ".ssg-profile"
    if create and not profile.exists():
        profile.mkdir(parents=True, exist_ok=False)
        marker.write_text(MARK, encoding="ascii")
    if not marker.is_file() or marker.read_text(encoding="ascii").strip() != MARK:
        raise ValueError("独立实例尚未构建或同名目录属于其他项目。请检查 --instances 位置。")
    for item in profile.iterdir():
        if item.is_symlink() or item.resolve().parent != profile:
            raise ValueError("独立实例包含外部链接，已停止。")


def make_pack(named, target):
    """Derive the optional demo drop table from the user's own vanilla game."""
    key = "data/minecraft/loot_tables/gameplay/piglin_bartering.json"
    with ZipFile(named) as src:
        table = json.loads(src.read(key))
    entries = table["pools"][0]["entries"]
    selected = [e for e in entries if e["name"] in ("minecraft:ender_pearl", "minecraft:string")]
    if len(selected) != 2 or any(e["weight"] != 20 for e in selected):
        raise ValueError("非预期的交易表。")
    for item in selected:
        item["weight"] = 200
    if sum(e["weight"] for e in entries) != 783:
        raise ValueError("非预期的交易权重。")
    meta = {"pack": {"pack_format": 5, "description": "SSG demo: pearls and string x10 weight"}}
    with ZipFile(target, "w") as pack:
        for name, data in (("pack.mcmeta", meta), (key, table)):
            pack.writestr(ZipInfo(name), json.dumps(data, sort_keys=True))


def make_manifest(game):
    spec = localplay._version(game)
    spec["id"] = PROFILE
    for key in ("downloads", "logging", "jar"):
        spec.pop(key, None)
    spec["javaVersion"] = {"component": "java-runtime-gamma", "majorVersion": 17}
    spec["arguments"]["jvm"][:0] = ["-XX:ActiveProcessorCount=8", "-Dlog4j2.formatMsgNoLookups=true"]
    spec["arguments"]["game"].extend(["--disableMultiplayer", "--disableChat"])
    for lib in spec["libraries"]:
        if lib["name"].startswith("org.apache.logging.log4j:"):
            name = lib["name"].split(":")[1]
            rel = localplay._logging_path(name)
            data = (game / "libraries" / rel).read_bytes()
            lib["name"] = f"org.apache.logging.log4j:{name}:{localplay.LOG4J_VERSION}"
            lib["downloads"] = {"artifact": {
                "path": rel, "sha1": hashlib.sha1(data).hexdigest(), "size": len(data),
                "url": "https://libraries.minecraft.net/" + rel}}
    return spec


def overlay(named, classes, target):
    patch = {p.relative_to(classes).as_posix(): p for p in classes.rglob("*.class")
             if not p.name.startswith("Hooks")}
    game_files = {n for n in patch if not n.startswith("tas/")}
    if game_files != {n + ".class" for n in (
        "net/minecraft/client/Minecraft", "net/minecraft/client/Camera",
        "net/minecraft/client/MouseHandler", "net/minecraft/client/gui/Gui",
        "net/minecraft/client/renderer/ItemInHandRenderer", "net/minecraft/server/MinecraftServer",
        "net/minecraft/world/entity/boss/enderdragon/phases/DragonHoldingPatternPhase")}:
        raise ValueError("挂接的游戏类与目标版本不一致。")
    with ZipFile(named) as src, ZipFile(target, "w", ZIP_DEFLATED, compresslevel=2) as out:
        for name in src.namelist():
            if name not in patch:
                out.writestr(name, src.read(name))
        for name, path in sorted(patch.items()):
            out.write(path, name)
    with ZipFile(target) as built:
        if built.testzip() or len(built.namelist()) != len(set(built.namelist())):
            raise ValueError("实例 jar 校验失败。")
        for name in ("T", "Live", "PclRun", "Driver", "Front", "Fort", "Road", "Door", "End"):
            built.getinfo(f"tas/{name}.class")


def build(game, profile, java, javac):
    check_profile(profile, create=True)
    work = profile / ".build"
    named, asm = remap.prepare(game, work, java, javac)
    localplay.ensure_logging(game)
    libraries = localplay.vanilla_classpath(game)
    with tempfile.TemporaryDirectory(dir=work) as tmp:
        stage = Path(tmp)
        make_pack(named, stage / PACK)
        source = stage / "BuildInfo.java"
        source.write_text('package tas; final class BuildInfo { static final String PACK_HASH = "' +
                          digest(stage / PACK) + '"; }\n', encoding="ascii")
        classes = stage / "classes"
        classes.mkdir()
        cp = os.pathsep.join((str(named), asm, libraries))
        sources = [source, ROOT / "build/Hooks.java", *sorted(ROOT.glob("src/tas/*.java"))]
        subprocess.run([javac, "-J-Duser.language=en", "--release", "17", "-proc:none", "-encoding", "UTF-8", "-cp", cp,
                        "-d", classes, *sources], check=True)
        subprocess.run([java, "-cp", str(classes) + os.pathsep + cp, "Hooks", named, classes], check=True)
        jar = PROFILE + ".jar"
        manifest = PROFILE + ".json"
        overlay(named, classes, stage / jar)
        (stage / manifest).write_text(json.dumps(make_manifest(game), indent=2), encoding="utf-8")
        stamp = {"source": source_id(), "files": {n: digest(stage / n) for n in (jar, PACK)}}
        (stage / "build.json").write_text(json.dumps(stamp), encoding="ascii")
        for name in (jar, manifest, PACK, "build.json"):
            (stage / name).replace(profile / name)
    (profile / "PCL").mkdir(exist_ok=True)
    for name, contents in (("PCL/Setup.ini", "VersionArgumentIndieV2:True\n"), ("options.txt", OPTIONS)):
        if not (profile / name).exists():
            (profile / name).write_text(contents, encoding="utf-8")


def check_build(profile):
    check_profile(profile)
    stamp = json.loads((profile / "build.json").read_text(encoding="ascii"))
    if stamp["source"] != source_id() or any(
        stamp["files"].get(n) != digest(profile / n) for n in (PROFILE + ".jar", PACK)
    ):
        raise ValueError("源码或实例已变，请关闭专用游戏窗口后重新运行 build。")
