#!/usr/bin/env bash
# ---------------------------------------------------------------------------
# MinGW-w64 构建脚本 —— 替代原工程的 CMake + MSVC
#
# 【实验性 / EXPERIMENTAL】
# 本脚本从未完整验证过：它能产出 injector.exe 与 Vape-v4.21Native.dll，但
#   - compat/msvc_secure.h 的 34 处安全 CRT 替代实现只按 MSVC 文档对齐，未跑通
#   - native_bridge.c 的 VEH + setjmp 异常保护分支未在真实注入中验证
#   - GUI 加载器（loader_gui，GDI+ + C++17）完全未纳入，只出 DLL 和控制台注入器
# 发布构建请走 CMake + MSVC（gradlew prepareInjectionBundle），那是唯一受支持的路径。
#
# 用法（在 Git Bash 里）：
#   export VAPE421_JAVA_HOME="D:/伍志豪/zulu8.96.0.19-ca-jdk8.0.502-win_x64"
#   bash native/build_mingw.sh            # 编 injector.exe + Vape-v4.21Native.dll
#   bash native/build_mingw.sh injector   # 只编注入器
#   bash native/build_mingw.sh dll        # 只编 DLL
#   bash native/build_mingw.sh clean
#
# 可选：内嵌 Java 载荷（需要先产出 jar）
#   export VAPE421_PRODUCT_JAR="build/libs/xxx-injection.jar"
#
# 未纳入：GUI 加载器（GDI+ 自绘 + C++17，需要单独适配，见 native/README.md）
# ---------------------------------------------------------------------------
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
OUT="$ROOT/build/mingw"
# 后续所有相对路径（源文件、-include、payload.rc.in）都以 native 目录为基准
cd "$ROOT"
CC="${CC:-gcc}"
WINDRES="${WINDRES:-windres}"
JAVA_HOME="${VAPE421_JAVA_HOME:-${JAVA_HOME:-}}"

DEFS=(-DWIN32_LEAN_AND_MEAN -D_CRT_SECURE_NO_WARNINGS -DUNICODE -D_UNICODE
      -D_WIN32_WINNT=0x0601 -DWINVER=0x0601)
BASE=(-O2 -std=gnu11 -Wall -Wextra -Wno-unused-parameter -Wno-unused-function)
SHIM=(-include compat/msvc_secure.h)

need_java() {
    if [ -z "$JAVA_HOME" ]; then
        echo "错误：未设置 VAPE421_JAVA_HOME（需要含 jni.h / jvmti.h 的 JDK）" >&2
        exit 1
    fi
    if [ ! -f "$JAVA_HOME/include/jni.h" ]; then
        echo "错误：$JAVA_HOME/include/jni.h 不存在" >&2
        exit 1
    fi
    if [ ! -f "$JAVA_HOME/include/jvmti.h" ]; then
        echo "错误：$JAVA_HOME/include/jvmti.h 不存在（JDK 8 才有，JRE 不行）" >&2
        exit 1
    fi
}

jni_flags() {
    printf '%s\n' "-I$JAVA_HOME/include" "-I$JAVA_HOME/include/win32"
}

compile_object() {
    local source="$1"
    local object="$2"
    shift 2
    echo "  [CC] $(basename "$source")"
    "$CC" "${BASE[@]}" "${DEFS[@]}" "${SHIM[@]}" \
        -I"$ROOT" "$@" -c "$source" -o "$object"
}

build_injector() {
    mkdir -p "$OUT"
    echo "==> 构建 injector.exe"
    compile_object injector.c "$OUT/injector.o"
    compile_object injector_main.c "$OUT/injector_main.o"
    # 原工程 CMake 里没有独立的 console 注入器 target，injector_icon.rc 是孤儿文件；
    # 这条 MinGW 路径自己编它，否则产物是默认白纸图标。
    echo "  [RC] injector_icon.rc"
    ( cd "$ROOT" && "$WINDRES" --codepage=65001 -I"$ROOT" \
        injector_icon.rc "$OUT/injector_icon.o" )
    echo "  [LD] injector.exe"
    "$CC" -municode -mconsole \
        "$OUT/injector.o" "$OUT/injector_main.o" "$OUT/injector_icon.o" \
        -o "$OUT/injector.exe" -static -static-libgcc -luser32
}

build_dll() {
    need_java
    mkdir -p "$OUT"
    echo "==> 构建 Vape-v4.21Native.dll"

    local jni=()
    while IFS= read -r flag; do jni+=("$flag"); done < <(jni_flags)

    compile_object dllmain.c "$OUT/dllmain.o" "${jni[@]}"
    compile_object loader_bootstrap.c "$OUT/loader_bootstrap.o" "${jni[@]}"
    compile_object native_bridge.c "$OUT/native_bridge.o" "${jni[@]}"
    # 反射加载器在目标进程里按"文件布局副本"执行，此时 DLL 尚未正常映射，
    # 任何对辅助函数的调用都会跳到未填充的地址：
    #   -fno-stack-protector  避免 __stack_chk_fail 桩
    #   -mno-stack-arg-probe  避免 ___chkstk_ms 栈探测调用（gcc 默认会插）
    compile_object reflective_loader.c "$OUT/reflective_loader.o" \
        -fno-stack-protector -mno-stack-arg-probe "${jni[@]}"

    local objects=("$OUT/dllmain.o" "$OUT/loader_bootstrap.o" \
                   "$OUT/native_bridge.o" "$OUT/reflective_loader.o")

    if [ -n "${VAPE421_PRODUCT_JAR:-}" ] && [ -f "${VAPE421_PRODUCT_JAR}" ]; then
        echo "  [RC] 内嵌载荷 $(basename "$VAPE421_PRODUCT_JAR")"
        local jar_posix
        jar_posix="$(cd "$(dirname "$VAPE421_PRODUCT_JAR")" && pwd)/$(basename "$VAPE421_PRODUCT_JAR")"
        sed "s|@VAPE421_PRODUCT_JAR_RC_PATH@|$jar_posix|g" "$ROOT/payload.rc.in" \
            > "$OUT/payload.rc"
        ( cd "$ROOT" && "$WINDRES" --codepage=65001 -I"$ROOT" \
            "$OUT/payload.rc" "$OUT/payload.o" )
        objects+=("$OUT/payload.o")
    else
        echo "  [!!] 未设置 VAPE421_PRODUCT_JAR，DLL 将不含内嵌载荷（仅用于冒烟测试）"
    fi

    echo "  [LD] Vape-v4.21Native.dll"
    "$CC" -shared -static -static-libgcc \
        "${objects[@]}" -o "$OUT/Vape-v4.21Native.dll" -luser32 -lws2_32
}

case "${1:-all}" in
    all)      build_injector; build_dll ;;
    injector) build_injector ;;
    dll)      build_dll ;;
    clean)    rm -rf "$OUT"; echo "已清理 $OUT" ;;
    *)
        echo "用法: $0 [all|injector|dll|clean]" >&2
        exit 2
        ;;
esac

echo "完成，产物在 $OUT"
ls -1 "$OUT" 2>/dev/null | grep -E '\.(exe|dll)$' || true
