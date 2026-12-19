/*
 * aapt2 的 aarch64 包装器。
 *
 * Google 只为 aapt2 发布 linux-x86_64 版本，ARM64 主机无法直接运行，
 * 这里用 aarch64 ELF 包装器设置 qemu 的 sysroot 环境后转交给
 * qemu-x86_64-static 执行真正的 aapt2。
 *
 * 编译：gcc -O2 -o aapt2 aapt2-wrapper.c
 * 注意：输出文件名必须以 aapt2 结尾（AGP 会校验 override 路径后缀）。
 */
#define _GNU_SOURCE
#include <unistd.h>
#include <stdlib.h>
#include <stdio.h>

#ifndef QEMU_BIN
#define QEMU_BIN "/usr/bin/qemu-x86_64-static"
#endif

#ifndef AAPT2_BIN
#define AAPT2_BIN "/workspace/tools/aapt2x/aapt2"
#endif

#ifndef QEMU_LD_PREFIX_DIR
#define QEMU_LD_PREFIX_DIR "/workspace/amd64-root"
#endif

#ifndef QEMU_LIB_PATH
#define QEMU_LIB_PATH "/usr/lib/x86_64-linux-gnu"
#endif

int main(int argc, char **argv) {
    setenv("QEMU_LD_PREFIX", QEMU_LD_PREFIX_DIR, 1);
    setenv("LD_LIBRARY_PATH", QEMU_LIB_PATH, 1);

    char **args = (char **) malloc(sizeof(char *) * (argc + 3));
    if (args == NULL) {
        return 127;
    }
    args[0] = (char *) QEMU_BIN;
    args[1] = (char *) AAPT2_BIN;
    for (int i = 1; i < argc; i++) {
        args[i + 1] = argv[i];
    }
    args[argc + 1] = NULL;

    execv(QEMU_BIN, args);
    perror("execv");
    return 127;
}
