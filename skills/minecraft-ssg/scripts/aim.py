#!/usr/bin/env python3
"""Minecraft Java 1.16.1 末地第二颗珍珠计算器。只计算传入的脚部坐标。

示例
    python aim.py 30.5 62.42 14
    python aim.py 22.2 62.42 20.5 --mode stand --json

坐标使用起跳后第一个 tick 的 F3 XYZ。地面坐标只用于判断何时起跳。
疾跑时，起跳前先沿目标方向直跑。原地跳时，先完全停稳。
"""

import argparse
import json
import math
import sys

SEED = "-6405782700478242821"
RUN_TARGET = (-13.06, 88.04, 37.30)
STAND_TARGET = (-12.85, 88.04, 37.12)
AFTER_LANDING = (-14.5, 88.0, 37.5)
STAND_POINT = (22.2, 20.5)
RUN_SPEED = 0.170
JUMP_SPEED = 0.3332
PEARL_SPEED = 1.5
ORIGIN_HEIGHT = 1.52  # 眼高 1.62，投掷物从眼下 0.1 格处生成。


def solve_arc(distance, rise, running):
    """按每 tick 阻力 0.99、重力 0.03 反推下降段的瞄准角度。"""
    best = None
    samples = range(2250, 3001) if running else range(920, 199, -1)
    for k in samples:
        t = k * (0.02 if running else 0.1)
        drag = 0.99 ** t
        f = 100 * (1 - drag)
        u = distance / f - (RUN_SPEED if running else 0.0)
        v = (rise + 3 * (t - f)) / f - JUMP_SPEED
        if (v + JUMP_SPEED + 3) * drag - 3 > -0.2:
            continue
        speed = math.hypot(u, v)
        error = abs(speed - PEARL_SPEED)
        if running and speed > PEARL_SPEED:
            continue
        if error <= 0.002 and (best is None or error < best[0]):
            best = (error, -math.degrees(math.atan2(v, u)), t)
            if running:
                break
    return None if best is None else best[1:]


def crossing(x, y, z, yaw, pitch, running):
    """逐 tick 推进无散布轨迹，估算与柱顶水平面的交点。"""
    a, b = math.radians(yaw), math.radians(pitch)
    horizontal = PEARL_SPEED * math.cos(b) + (RUN_SPEED if running else 0.0)
    vx, vz = -math.sin(a) * horizontal, math.cos(a) * horizontal
    vy = JUMP_SPEED - PEARL_SPEED * math.sin(b)
    y += ORIGIN_HEIGHT
    for n in range(100):
        if vy < 0 and y >= 88 > y + vy:
            part = (88 - y) / vy
            return x + vx * part, z + vz * part, n + part
        x, y, z = x + vx, y + vy, z + vz
        vx, vy, vz = vx * 0.99, vy * 0.99 - 0.03, vz * 0.99
    return None


def recommend(x, y, z, *, mode="auto", vy=None, health=None, cooldown=0):
    """返回建议字典。hold 表示请先调整条件，aim 表示给出理论角度。"""
    if mode not in ("auto", "run", "stand"):
        raise ValueError("模式必须是 auto、run 或 stand。")
    if not all(math.isfinite(v) for v in (x, y, z, vy, health) if v is not None):
        raise ValueError("请使用有限数值。")
    if not isinstance(cooldown, int) or cooldown < 0 or (health is not None and health < 0):
        raise ValueError("生命值和剩余冷却 tick 不能为负。")

    near_stand = math.hypot(x - STAND_POINT[0], z - STAND_POINT[1]) <= 2.5
    running = mode == "run" or (mode == "auto" and not near_stand)
    target = RUN_TARGET if running else STAND_TARGET
    dx, dz = target[0] - x, target[2] - z
    d = math.hypot(dx, dz)
    result = {"seed": SEED, "status": "hold", "mode": "run" if running else "stand"}

    def hold(reason):
        result["message"] = reason
        return result

    if cooldown > 0:
        return hold("珍珠仍在冷却，冷却结束后请重新取坐标。")
    if health is not None and (health <= 6 if running else health < 8.75):
        return hold("当前生命值偏低，先恢复再尝试上柱。")
    if abs(y - 88) < 0.05 and math.hypot(x + 12.5, z - 39.5) < 4:
        return hold("已在柱顶高度。确认脚下有方块，再移到 (-14.5, 88, 37.5)。")
    base = 62 if y >= 61.99 else 61
    ground = abs(y - base) < 0.011
    if not ground and abs(y - base - 0.42) > 0.015:
        return hold("请用 Y=61 或 62 的起跳点，出手时脚部 Y 应约为 61.42 或 62.42。")
    if running:
        threshold = 49.95 if base == 62 else 48.70
        if d >= threshold:
            return hold(f"距目标 {d:.2f} 格。朝 (-13.06, 37.30) 直线疾跑，水平距离小于 {threshold:.2f} 格时再起跳。")
        if d <= 43.5 or not (24 <= x <= 34 and 10 <= z <= 19):
            return hold("已偏离疾跑投珠区。可在 XZ=(22.2, 20.5) 附近停稳，改用原地跳投。")
    elif not near_stand or math.hypot(x + 14.75, z - 37.55) > 41.5:
        return hold("请先到 XZ=(22.2, 20.5) 附近停稳，再原地跳投。")

    if ground:
        if running and not solve_arc(d - 0.48, target[1] - base - 0.42 - ORIGIN_HEIGHT, True):
            return hold("距离不适合疾跑跳投。请在 XZ=(22.2, 20.5) 附近停稳，改用原地跳投。")
        action = "沿目标方向保持疾跑并起跳" if running else "停稳后原地起跳"
        return hold(f"当前位置仍在地面。{action}，用下一 tick 的脚部 XYZ 重新计算。")
    if vy is not None and not (0.315 < vy < 0.35):
        return hold("竖直速度与起跳后的第一个 tick 不符。等落地后重新起跳。")
    aim = solve_arc(d, target[1] - y - ORIGIN_HEIGHT, running)
    if aim is None:
        return hold("此处没有可靠的下降弧线。请在 XZ=(22.2, 20.5) 附近停稳后原地跳投。")
    pitch, t = aim
    yaw = math.degrees(math.atan2(-dx, dz))
    hit = crossing(x, y, z, yaw, pitch, running)
    if hit is None or abs(hit[2] - t) > 1 or not (-14 <= hit[0] <= -11 and 36 <= hit[1] < 38):
        return hold("估算轨迹偏离柱顶安全落点，请重新调整起跳位置。")
    result.update(
        status="aim", yaw=round(yaw, 3), pitch=round(pitch, 3),
        flight_ticks=round(hit[2], 2), target=target,
        landing=(round(hit[0], 2), 88.0, round(hit[1], 2)), stand=AFTER_LANDING,
        message="沿柱顶北侧落地，避开水晶。确认站稳后移到 (-14.5, 88, 37.5)，保留第三颗珍珠回祭坛。"
    )
    return result


def main(argv=None):
    parser = argparse.ArgumentParser(
        description=f"Java 1.16.1，种子 {SEED}。计算末地三珠高桥路线的第二颗珍珠。",
        epilog="仅供预演。请核实生命值、冷却、起跳方向和脚下方块。散布、障碍和实体可能改变实际落点。"
    )
    for axis in "xyz":
        parser.add_argument(axis, type=float, help=f"脚部 {axis.upper()} 坐标")
    parser.add_argument("--mode", choices=("auto", "run", "stand"), default="auto",
                        help="按位置判断、疾跑跳投或原地跳投。默认按位置判断。")
    parser.add_argument("--vy", type=float, help="当前竖直速度，单位为格/tick")
    parser.add_argument("--health", type=float, help="当前生命值，满血为 20 点")
    parser.add_argument("--cooldown", type=int, default=0, help="珍珠剩余冷却 tick")
    parser.add_argument("--json", action="store_true", help="输出 JSON")
    args = parser.parse_args(argv)
    try:
        out = recommend(args.x, args.y, args.z, mode=args.mode, vy=args.vy,
                        health=args.health, cooldown=args.cooldown)
    except ValueError as exc:
        parser.error(str(exc))
    if args.json:
        print(json.dumps(out, ensure_ascii=False))
    elif out["status"] == "hold":
        print("暂缓投掷。", out["message"], sep="")
    else:
        action = "疾跑跳投" if out["mode"] == "run" else "原地跳投"
        print(f"{action}，假设正处于起跳后第一个 tick，生命值足够且珍珠可用。")
        print(f"yaw {out['yaw']:.3f}°，pitch {out['pitch']:.3f}°，预计飞行 {out['flight_ticks']:.2f} tick。")
        print(f"无散布时预计与柱顶平面交于 {out['landing']}。{out['message']}")
        print("未检查障碍、实体或随机散布，实际落点可能偏移。")
    return 0 if out["status"] == "aim" else 1


if __name__ == "__main__":
    for stream in (sys.stdout, sys.stderr):
        if hasattr(stream, "reconfigure") and not stream.isatty():
            stream.reconfigure(encoding="utf-8")
    sys.exit(main())

