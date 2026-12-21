"""Create the local Java 1.16.1 compile target. Never distribute the resulting JAR."""
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import tempfile
from urllib.request import urlopen


CLIENT = "b4831e7b63b10588ff06ea86322108d916c536446f3aea3ae988b7fe3e1f66ef"
MAP_ID = "ddf517a4f6750f4c15189de4e03246ae1f916cf5"
MAPPINGS = "6cc374f819bca44d940f8912044b07bdac3e240a02e37117ae1d4ad63c21409b"
LOADER = "9ed7b7f4197153ad97d71b4b9cd9148989e8f0c600934b035ce45f3ef003efc0"
ASM = {
    "asm": "876eab6a83daecad5ca67eb9fcabb063c97b5aeb8cf1fca7a989ecde17522051",
    "asm-analysis": "e640732fbcd3c6271925a504f125e38384688f4dfbbf92c8622dfcee0d09edb9",
    "asm-commons": "3301a1c1cb4c59fcc5292648dac1d7c5aed4c0f067dfbe88873b8cdfe77404f4",
    "asm-tree": "14b7880cb7c85eed101e2710432fc3ffb83275532a6a894dc4c4095d49ad59f1",
    "asm-util": "8ba0460ecb28fd0e2980e5f3ef3433a513a457bc077f81a53bdc75b587a08d15",
}
FABRIC = "https://maven.fabricmc.net/"
CENTRAL = "https://repo.maven.apache.org/maven2/"


def _matches(path, expected):
    return path.is_file() and hashlib.sha256(path.read_bytes()).hexdigest() == expected


def _dependency(cache, source, expected, *urls):
    target = cache / source.name
    if _matches(target, expected):
        return target
    if _matches(source, expected):
        return source
    for url in urls:
        try:
            with urlopen(url, timeout=35) as response:
                if not response.geturl().startswith("https://"):
                    raise OSError("Expected HTTPS")
                data = response.read(8 * 1024 * 1024)
            if hashlib.sha256(data).hexdigest() != expected:
                raise OSError("SHA-256 mismatch")
            with tempfile.TemporaryDirectory(dir=cache) as tmp:
                download = Path(tmp) / target.name
                download.write_bytes(data)
                download.replace(target)
            return target
        except OSError as exc:
            error = exc
    raise RuntimeError(f"无法获取已校验的 {target.name}。可将官方文件放入 {cache} 后重试。") from error


def _mapping_table(source, output):
    """Convert Mojang's ProGuard names to class/member rows with JVM descriptors."""
    lines = [s for s in source.read_text(encoding="utf-8").splitlines()
             if s and not s.startswith("#")]
    names = dict(s[:-1].split(" -> ") for s in lines if not s.startswith(" "))
    primitive = dict(int="I", byte="B", long="J", short="S", char="C", void="V",
                     boolean="Z", double="D", float="F")

    def desc(t):
        if t.endswith("[]"):
            return "[" + desc(t[:-2])
        return primitive.get(t, "L" + names.get(t, t).replace(".", "/") + ";")

    with output.open("w", encoding="utf-8") as table:
        for line in lines:
            if not line.startswith(" "):
                name, owner = line[:-1].replace(".", "/").split(" -> ")
                print("C", owner, name, file=table)
                continue
            member, alias = line.strip().split(" -> ")
            result, name = re.sub(r"^\d+:\d+:", "", member).split(" ")
            if "(" not in name:
                print("F", owner, alias, desc(result), name, file=table)
            elif not name.startswith("<"):
                name, args = name[:-1].split("(")
                sig = "(" + "".join(desc(t) for t in args.split(",") if t) + ")" + desc(result)
                print("M", owner, alias, sig, name, file=table)


def prepare(game: Path, work: Path, java: str, javac: str) -> tuple[Path, str]:
    """Return the locally remapped client and the ASM classpath for compiling Hooks."""
    game, work = Path(game).resolve(), Path(work).resolve()
    version = game / "versions" / "1.16.1"
    client = version / "1.16.1.jar"
    manifest = version / "1.16.1.json"
    if not manifest.is_file() or not _matches(client, CLIENT):
        raise RuntimeError("请先用启动器安装并运行一次未改动的 Java 版 1.16.1，再指定其 .minecraft 目录。")
    if json.loads(manifest.read_text(encoding="utf-8-sig")).get("id") != "1.16.1":
        raise RuntimeError("版本文件与 1.16.1 不匹配。")
    cache = work / "deps"
    cache.mkdir(parents=True, exist_ok=True)
    mappings = _dependency(cache, version / "client.txt", MAPPINGS,
                           f"https://piston-data.mojang.com/v1/objects/{MAP_ID}/client.txt")
    libs = game / "libraries"
    loader_path = "net/fabricmc/fabric-loader/0.16.14/fabric-loader-0.16.14.jar"
    loader = _dependency(cache, libs / loader_path, LOADER, FABRIC + loader_path)
    jars = []
    for name, expected in ASM.items():
        resource = f"org/ow2/asm/{name}/9.8/{name}-9.8.jar"
        jars.append(_dependency(cache, libs / resource, expected, CENTRAL + resource, FABRIC + resource))
    asm = os.pathsep.join(map(str, jars))
    cp = str(loader) + os.pathsep + asm
    source = Path(__file__).resolve().parent / "build" / "MapGame.java"
    named = work / "named.jar"
    with tempfile.TemporaryDirectory(dir=work) as tmp:
        stage = Path(tmp)
        table = stage / "map.txt"
        _mapping_table(mappings, table)
        subprocess.run([javac, "--release", "17", "-proc:none", "-encoding", "UTF-8",
                        "-classpath", cp, "-d", stage, source], check=True)
        subprocess.run([java, "-classpath", str(stage) + os.pathsep + cp, "MapGame",
                        table, client, stage / "named.jar"], check=True)
        (stage / "named.jar").replace(named)
    return named, asm
