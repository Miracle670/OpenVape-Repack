#ifndef VAPE421_COMPAT_MSVC_SECURE_H
#define VAPE421_COMPAT_MSVC_SECURE_H

/*
 * MinGW-w64 安全 CRT 兼容层
 * ------------------------------------------------------------------
 * 本机工具链（MinGW-Builds gcc 16.2.0）的头文件里完全没有
 * MINGW_HAS_SECURE_API，也就是说不提供 MSVC 那一组 "安全 CRT" 函数。
 * 原生层有 35 处调用，直接换 gcc 会全部报未声明：
 *
 *     _snwprintf_s   16    _vsnwprintf_s  1
 *     wcsncpy_s       9    strcpy_s       3
 *     swprintf_s      4    _wfopen_s      1
 *
 * 这里用标准 C 给出等价实现，语义对齐 MSVC：
 *   - 指针为空 / 缓冲区长度为 0 -> 返回 EINVAL，不触碰内存
 *   - 内容被截断 -> 保证以 '\0' 收尾并返回 -1（MSVC 的 _s 系列同样返回 -1）
 *   - count 传 _TRUNCATE 时按"能写多少写多少"处理
 *
 * 用编译器的 -include 强制包含，不需要改动任何原有源码；MSVC 下本文件
 * 整体编译为空，保证同一份代码两边都能过。
 */

#if defined(_MSC_VER)

/* MSVC 自带这些函数，禁止重复定义。 */

#else

#include <errno.h>
#include <stdarg.h>
#include <stdio.h>
#include <string.h>
#include <wchar.h>

#ifndef _TRUNCATE
#define _TRUNCATE ((size_t)-1)
#endif

static __inline int _vsnwprintf_s(wchar_t *buffer, size_t sizeOfBuffer,
        size_t count, const wchar_t *format, va_list argptr) {
    int written;
    if (buffer == NULL || sizeOfBuffer == 0 || format == NULL) {
        errno = EINVAL;
        return -1;
    }
    written = vswprintf(buffer, sizeOfBuffer, format, argptr);
    if (written < 0 || (size_t)written >= sizeOfBuffer) {
        /* vswprintf 截断时行为依实现而异，这里强制收尾 */
        buffer[sizeOfBuffer - 1] = L'\0';
        return -1;
    }
    if (count != _TRUNCATE && (size_t)written > count) {
        buffer[count] = L'\0';
        return -1;
    }
    return written;
}

static __inline int _snwprintf_s(wchar_t *buffer, size_t sizeOfBuffer,
        size_t count, const wchar_t *format, ...) {
    va_list argptr;
    int result;
    va_start(argptr, format);
    result = _vsnwprintf_s(buffer, sizeOfBuffer, count, format, argptr);
    va_end(argptr);
    return result;
}

static __inline int swprintf_s(wchar_t *buffer, size_t sizeOfBuffer,
        const wchar_t *format, ...) {
    va_list argptr;
    int result;
    va_start(argptr, format);
    result = _vsnwprintf_s(buffer, sizeOfBuffer, _TRUNCATE, format, argptr);
    va_end(argptr);
    return result;
}

/*
 * 返回值必须严格对齐 MSVC，因为调用点用它判断"路径是否被截断"：
 *   dllmain.c:276  if (wcsncpy_s(...) != 0) return 0;   -- jar 路径
 *   dllmain.c:1172 if (wcsncpy_s(...) != 0) return 0;   -- manual-map 安装目录
 * MSVC 语义：截断时 count==_TRUNCATE 返回 STRUNCATE(80)，否则返回 ERANGE(34)。
 * 若这里恒返回 0，超长路径会被静默截断后继续使用。
 */
static __inline int wcsncpy_s(wchar_t *dest, size_t destsz,
        const wchar_t *src, size_t count) {
    size_t index = 0;
    size_t src_len;

    if (dest == NULL || destsz == 0) {
        return EINVAL;
    }
    if (src == NULL) {
        dest[0] = L'\0';
        return 0;
    }
    src_len = wcslen(src);

    if (count == _TRUNCATE) {
        /* 尽可能多拷，截断则返回 STRUNCATE */
        while (index + 1 < destsz && index < src_len) {
            dest[index] = src[index];
            ++index;
        }
        dest[index] = L'\0';
        return index < src_len ? 80 /* STRUNCATE */ : 0;
    }

    if (count >= destsz) {
        /* count 明显放不下：MSVC 置空并返回 ERANGE */
        dest[0] = L'\0';
        return ERANGE;
    }
    while (index < count && index < src_len) {
        dest[index] = src[index];
        ++index;
    }
    dest[index] = L'\0';
    return 0;
}

static __inline int wcscpy_s(wchar_t *dest, size_t destsz, const wchar_t *src) {
    return wcsncpy_s(dest, destsz, src, _TRUNCATE);
}

static __inline int strcpy_s(char *dest, size_t destsz, const char *src) {
    size_t length;
    if (dest == NULL || destsz == 0) {
        return EINVAL;
    }
    if (src == NULL) {
        dest[0] = '\0';
        return 0;
    }
    length = strlen(src);
    if (length + 1 > destsz) {
        dest[0] = '\0';
        return ERANGE;
    }
    memcpy(dest, src, length + 1);
    return 0;
}

static __inline int _wfopen_s(FILE **file, const wchar_t *filename,
        const wchar_t *mode) {
    wchar_t clean[32];
    const wchar_t *comma;
    size_t length;

    if (file == NULL) {
        return EINVAL;
    }
    *file = NULL;
    if (filename == NULL || mode == NULL) {
        return EINVAL;
    }
    /*
     * 调用点用的是 MSVC 专有的 "a, ccs=UTF-8"（dllmain.c:224）。
     * MinGW 的 _wfopen 把 mode 原样交给 fopen，多出来的 ", ccs=UTF-8"
     * 属于非法 mode，fopen 会直接返回 NULL —— 整个日志就打不开了。
     * 这里把逗号之后的部分剥掉，先保证文件能打开；编码差异只影响
     * 非 ASCII 字符的落盘形式，不影响功能。
     */
    comma = wcschr(mode, L',');
    length = comma != NULL ? (size_t)(comma - mode) : wcslen(mode);
    if (length >= sizeof(clean) / sizeof(clean[0])) {
        length = sizeof(clean) / sizeof(clean[0]) - 1;
    }
    wmemcpy(clean, mode, length);
    clean[length] = L'\0';
    *file = _wfopen(filename, clean);
    return *file != NULL ? 0 : errno;
}

#endif /* _MSC_VER */

#endif /* VAPE421_COMPAT_MSVC_SECURE_H */
