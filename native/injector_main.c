/*
 * 独立控制台注入器的入口。
 *
 * 原工程里 injector.c 只提供 console_main()，实际由 GUI 加载器
 * （loader_gui/main.cpp）调用：它把命令行裁掉 exe 名和 -nogui 之后再传进来，
 * 所以 console_main 见到的 argv[0] 就是 PID。
 *
 * 这里补一个 wmain，让我们能单独编出 injector.exe 做冒烟测试，
 * 参数约定与 GUI 那条路径保持一致。
 */

#include <windows.h>

int console_main(int argc, wchar_t **argv);

int wmain(int argc, wchar_t **argv) {
    if (argc <= 1) {
        /* 无参数：console_main 会打开自动刷新的进程选择器 */
        return console_main(0, NULL);
    }
    return console_main(argc - 1, argv + 1);
}
