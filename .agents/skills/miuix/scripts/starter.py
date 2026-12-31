"""Generate one Miuix settings shell. Never modify an existing module."""

import argparse
import re
from pathlib import Path

ASSETS = Path(__file__).resolve().parents[1] / "assets"
KEYWORDS = set(
    "as break class continue do else false for fun if in interface is null object "
    "package return super this throw true try typealias typeof val var when while".split()
)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--platform", required=True, choices=("android", "kmp", "jvm"))
    parser.add_argument("--theme", required=True, choices=("os3", "os4"))
    parser.add_argument("--layout", required=True, choices=("compact", "adaptive"))
    parser.add_argument("--package", required=True, help="Kotlin package, e.g. app.example.settings")
    parser.add_argument("--out", required=True, type=Path, help="New staging directory")
    parser.add_argument("--window", action="store_true", help="Include a Desktop JVM entry point")
    parser.add_argument("--jvm-target", help='KMP JVM target for --window: desktop for jvm("desktop"), jvm for jvm()')
    args = parser.parse_args()
    if args.window and args.platform == "android":
        parser.error("--window requires jvm or kmp with a Desktop JVM target")
    kmp = args.platform == "kmp"
    identifier = re.compile(r"[A-Za-z][A-Za-z0-9_]*")
    if args.jvm_target is not None:
        if not (kmp and args.window):
            parser.error("--jvm-target requires --platform kmp --window")
        if not identifier.fullmatch(args.jvm_target) or args.jvm_target == "common":
            parser.error("Use the JVM target name, e.g. desktop or jvm, not a path or common")
    parts = args.package.split(".")
    if any(not identifier.fullmatch(part) or part in KEYWORDS for part in parts):
        parser.error("Use dot-separated, unescaped Kotlin identifiers starting with a letter")
    if parts[0] == "kotlin":
        parser.error("The kotlin package is reserved for the standard library")
    if parts[0] == "java" and args.platform in ("jvm", "kmp"):
        parser.error("Choose a root package other than java for JVM-compatible sources")

    shared = "commonMain" if kmp else "main"
    desktop = f"{args.jvm_target or 'desktop'}Main" if kmp else "main"
    files = [
        (shared, ASSETS / "Settings.kt"),
        (shared, ASSETS / "DialogFocus.kt"),
        (shared, ASSETS / "NavigationPager.kt"),
        (shared, ASSETS / args.theme / "SettingsShell.kt"),
    ]
    if args.window:
        files.append((desktop, ASSETS / "desktop" / "SettingsWindow.kt"))
    try:
        args.out.mkdir(parents=True)
    except FileExistsError:
        parser.error(f"{args.out} already exists; use a new directory")
    for source_set, src in files:
        dest = args.out.joinpath("src", source_set, "kotlin", *parts, src.name)
        dest.parent.mkdir(parents=True, exist_ok=True)
        text = src.read_text(encoding="utf-8").replace("package demo.settings", f"package {args.package}", 1)
        if src.name == "Settings.kt" and args.theme == "os4":
            text = text.replace("Os3Shell()", "Os4Shell()", 1)
        if args.layout == "compact":
            text = text.replace("const val ADAPTIVE_LAYOUT = true", "const val ADAPTIVE_LAYOUT = false", 1)
        dest.write_text(text, encoding="utf-8")

    suffix = {"android": "-android", "jvm": "-desktop", "kmp": ""}[args.platform]
    # Both shells use plain preference rows. Glass exports blur, but not preference.
    modules = ["ui", "icons-symbol", "preference", "glass" if args.theme == "os4" else "blur"]
    if args.window and not kmp:
        modules.append("window")
    print("// Merge into the existing Compose module. Align with the project's verified Miuix version.")
    print('val miuixVersion = "0.9.5-rc08"')
    if kmp:
        print("kotlin {")
        print("    sourceSets {")
    indent = "        " if kmp else ""
    print(indent + ("commonMain.dependencies {" if kmp else "dependencies {"))
    for module in modules:
        # Settings.mode exposes ColorSchemeMode to consumers of a shared UI module.
        scope = "api" if kmp and module == "ui" else "implementation"
        print(f'{indent}    {scope}("top.yukonga.miuix.kmp:miuix-{module}{suffix}:$miuixVersion")')
    print(f'{indent}    implementation("androidx.navigationevent:navigationevent-compose:1.2.0")')
    print(indent + "}")
    if kmp:
        if args.window:
            print(f'        named("{desktop}") {{')
            print('            dependencies { implementation("top.yukonga.miuix.kmp:miuix-window:$miuixVersion") }')
            print("        }")
        print("    }")
        print("}")
    print(f"// Generated sources: {args.out / 'src'}")
    print("// Existing Compose host:")
    print(f"// {args.package}.SettingsApp(")
    print("//     value = value,")
    print("//     onChange = { edit -> value = edit(value) }")
    print("// )")
    if args.window:
        print(f"// Standalone Desktop entry: {args.package}.SettingsWindowKt (requires Compose Desktop runtime)")
    if args.platform != "jvm":
        print("// Android: compileSdk 37.2 or later. Use a NavigationEventDispatcherOwner, e.g. activity-compose 1.13.1.")
        print("// Android minSdk 24-32: see references/setup.md for the Blur manifest override and shader fallback.")


if __name__ == "__main__":
    main()
