// Thin C11 LD_PRELOAD syscall/libc trampoline for MTermux.
// All path rewriting, token patching, env sanitization, and execve/shebang logic
// lives in Rust (`rust/mtermux-core-rs/src/redirect.rs`).

#ifndef _GNU_SOURCE
#define _GNU_SOURCE
#endif

#include <dirent.h>
#include <dlfcn.h>
#include <errno.h>
#include <fcntl.h>
#include <limits.h>
#include <stdarg.h>
#include <stdbool.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/stat.h>
#include <sys/statfs.h>
#include <sys/statvfs.h>
#include <sys/syscall.h>
#include <sys/time.h>
#include <sys/types.h>
#include <sys/wait.h>
#include <unistd.h>
#include "mtermux_rust.h"

extern char** environ;

static const char OLD_FILES_16[] = "com.termux/files";
static const char NEW_FILES_16[] = "com.mtermux/file";
static const char OLD_CACHE_16[] = "com.termux/cache";
static const char NEW_CACHE_16[] = "com.mtermux/cach";
static const char USR_SH_PATH[]  = "/data/data/com.mtermux/file/usr/bin/sh";

static inline const char* resolvePath(const char* in, char buf[4096]) {
    return (in && in[0] && mtermux_rs_redirect_resolve_path(in, buf, 4096)) ? buf : in;
}

typedef struct {
    char* stack[128];
    char** data;
    size_t len, cap;
} VaArgs;

static void vaArgsInit(VaArgs* a, const char* arg0) {
    a->data = a->stack;
    a->len = 0;
    a->cap = 128;
    a->data[a->len++] = (char*)arg0;
}

static void vaArgsPush(VaArgs* a, char* p) {
    if (a->len == a->cap) {
        size_t ncap = a->cap * 2;
        char** nd = (char**)malloc(ncap * sizeof(char*));
        if (!nd) return;
        memcpy(nd, a->data, a->len * sizeof(char*));
        if (a->data != a->stack) free(a->data);
        a->data = nd;
        a->cap = ncap;
    }
    a->data[a->len++] = p;
}

static void vaArgsFree(VaArgs* a) {
    if (a->data != a->stack) free(a->data);
}

static inline int rawAccessAt(int dirfd, const char* path, int mode) {
    return (int)syscall(__NR_faccessat, dirfd, path, mode, 0);
}

static inline int rawOpenAt(int dirfd, const char* path, int flags, mode_t mode) {
    return (int)syscall(__NR_openat, dirfd, path, flags, mode);
}

static inline void fillSyntheticDirStat(struct stat* st) {
    if (!st) return;
    memset(st, 0, sizeof(*st));
    st->st_mode = S_IFDIR | 0700;
    st->st_nlink = 2;
    st->st_uid = getuid();
    st->st_gid = getgid();
    st->st_blksize = 4096;
}

static inline void patchIfRegAt(int dirfd, const char* path) {
    if (!path) return;
    struct stat st;
    if (syscall(__NR_newfstatat, dirfd, path, &st, AT_SYMLINK_NOFOLLOW) == 0 &&
        S_ISREG(st.st_mode) && st.st_size >= 16 && st.st_size <= 64 * 1024 * 1024) {
        mtermux_rs_redirect_patch_file_at(dirfd, path, (uint32_t)(st.st_mode & 07777), (size_t)st.st_size);
    }
}

static inline void patchReadlinkBuf(char* buf, ssize_t rc) {
    if (rc >= 16) {
        mtermux_rs_replace_all_16((uint8_t*)buf, (size_t)rc, (const uint8_t*)OLD_FILES_16, (const uint8_t*)NEW_FILES_16);
        mtermux_rs_replace_all_16((uint8_t*)buf, (size_t)rc, (const uint8_t*)OLD_CACHE_16, (const uint8_t*)NEW_CACHE_16);
    }
}

#define EXPORT_SYM __attribute__((visibility("default")))
#define RP(var, in) char var##_b[4096]; const char* var = resolvePath((in), var##_b)
#define EXTRACT_OPEN_MODE(flags) mode_t mode = 0; if (((flags) & O_CREAT) || (((flags) & O_TMPFILE) == O_TMPFILE)) { va_list ap; va_start(ap, flags); mode = (mode_t)va_arg(ap, int); va_end(ap); }

EXPORT_SYM int execve(const char* filename, char* const argv[], char* const envp[]) {
    RP(p, filename);
    patchIfRegAt(AT_FDCWD, p);
    return mtermux_rs_redirect_exec_resolved(filename, argv, envp);
}
EXPORT_SYM int execv(const char* filename, char* const argv[]) { return execve(filename, argv, environ); }
EXPORT_SYM int execvpe(const char* file, char* const argv[], char* const envp[]) { return mtermux_rs_redirect_exec_path(file, argv, envp); }
EXPORT_SYM int execvp(const char* file, char* const argv[]) { return execvpe(file, argv, environ); }

EXPORT_SYM int execl(const char* path, const char* arg0, ...) {
    VaArgs a; vaArgsInit(&a, arg0);
    va_list ap; va_start(ap, arg0);
    for (char* next; (next = va_arg(ap, char*)) != NULL; ) vaArgsPush(&a, next);
    va_end(ap); vaArgsPush(&a, NULL);
    int rc = execve(path, a.data, environ);
    vaArgsFree(&a); return rc;
}

EXPORT_SYM int execlp(const char* file, const char* arg0, ...) {
    VaArgs a; vaArgsInit(&a, arg0);
    va_list ap; va_start(ap, arg0);
    for (char* next; (next = va_arg(ap, char*)) != NULL; ) vaArgsPush(&a, next);
    va_end(ap); vaArgsPush(&a, NULL);
    int rc = execvpe(file, a.data, environ);
    vaArgsFree(&a); return rc;
}

EXPORT_SYM int execle(const char* path, const char* arg0, ...) {
    VaArgs a; vaArgsInit(&a, arg0);
    va_list ap; va_start(ap, arg0);
    for (char* next; (next = va_arg(ap, char*)) != NULL; ) vaArgsPush(&a, next);
    char* const* envp = va_arg(ap, char* const*);
    va_end(ap); vaArgsPush(&a, NULL);
    int rc = execve(path, a.data, envp);
    vaArgsFree(&a); return rc;
}

EXPORT_SYM int system(const char* command) {
    if (!command) return 1;
    pid_t pid = fork();
    if (pid < 0) return -1;
    if (pid == 0) {
        const char* sh = (rawAccessAt(AT_FDCWD, USR_SH_PATH, R_OK) == 0) ? USR_SH_PATH : "/system/bin/sh";
        char* argv[] = { (char*)"sh", (char*)"-c", (char*)command, NULL };
        mtermux_rs_redirect_exec_resolved(sh, argv, environ);
        _exit(127);
    }
    int status = 0;
    while (waitpid(pid, &status, 0) < 0) { if (errno != EINTR) return -1; }
    return status;
}

EXPORT_SYM int open(const char* p, int flags, ...) { EXTRACT_OPEN_MODE(flags); RP(rp, p); return rawOpenAt(AT_FDCWD, rp, flags, mode); }
EXPORT_SYM int open64(const char* p, int flags, ...) { EXTRACT_OPEN_MODE(flags); RP(rp, p); return rawOpenAt(AT_FDCWD, rp, flags, mode); }
EXPORT_SYM int openat(int dfd, const char* p, int flags, ...) { EXTRACT_OPEN_MODE(flags); RP(rp, p); return rawOpenAt(dfd, rp, flags, mode); }
EXPORT_SYM int openat64(int dfd, const char* p, int flags, ...) { EXTRACT_OPEN_MODE(flags); RP(rp, p); return rawOpenAt(dfd, rp, flags, mode); }

EXPORT_SYM FILE* fopen(const char* p, const char* m) {
    typedef FILE* (*fn_t)(const char*, const char*);
    static fn_t fn = NULL; if (!fn) fn = (fn_t)dlsym(RTLD_NEXT, "fopen");
    RP(rp, p); return fn ? fn(rp, m) : NULL;
}
EXPORT_SYM FILE* fopen64(const char* p, const char* m) {
    typedef FILE* (*fn_t)(const char*, const char*);
    static fn_t fn = NULL; if (!fn) fn = (fn_t)dlsym(RTLD_NEXT, "fopen64");
    if (!fn) fn = (fn_t)dlsym(RTLD_NEXT, "fopen");
    RP(rp, p); return fn ? fn(rp, m) : NULL;
}
EXPORT_SYM DIR* opendir(const char* name) {
    typedef DIR* (*fn_t)(const char*);
    static fn_t fn = NULL; if (!fn) fn = (fn_t)dlsym(RTLD_NEXT, "opendir");
    RP(rp, name); return fn ? fn(rp) : NULL;
}

EXPORT_SYM int fstatat(int dfd, const char* p, struct stat* st, int flags) {
    RP(rp, p);
    int rc = (int)syscall(__NR_newfstatat, dfd, rp, st, flags);
    if (rc != 0 && mtermux_rs_is_container_parent_dir(rp)) { fillSyntheticDirStat(st); return 0; }
    return rc;
}
EXPORT_SYM int stat(const char* p, struct stat* st) { return fstatat(AT_FDCWD, p, st, 0); }
EXPORT_SYM int stat64(const char* p, struct stat64* st) { return stat(p, (struct stat*)st); }
EXPORT_SYM int lstat(const char* p, struct stat* st) { return fstatat(AT_FDCWD, p, st, AT_SYMLINK_NOFOLLOW); }
EXPORT_SYM int lstat64(const char* p, struct stat64* st) { return lstat(p, (struct stat*)st); }
EXPORT_SYM int fstatat64(int dfd, const char* p, struct stat64* st, int flags) { return fstatat(dfd, p, (struct stat*)st, flags); }

EXPORT_SYM int statvfs(const char* p, struct statvfs* b) {
    typedef int (*fn_t)(const char*, struct statvfs*);
    static fn_t fn = NULL; if (!fn) fn = (fn_t)dlsym(RTLD_NEXT, "statvfs");
    RP(rp, p); if (!fn) { errno = ENOSYS; return -1; } return fn(rp, b);
}
EXPORT_SYM int statvfs64(const char* p, struct statvfs64* b) {
    typedef int (*fn_t)(const char*, struct statvfs64*);
    static fn_t fn = NULL; if (!fn) fn = (fn_t)dlsym(RTLD_NEXT, "statvfs64");
    if (!fn) fn = (fn_t)dlsym(RTLD_NEXT, "statvfs");
    RP(rp, p); if (!fn) { errno = ENOSYS; return -1; } return fn(rp, b);
}
EXPORT_SYM int statfs(const char* p, struct statfs* b) { RP(rp, p); return (int)syscall(__NR_statfs, rp, b); }
EXPORT_SYM int statfs64(const char* p, struct statfs64* b) { RP(rp, p); return (int)syscall(__NR_statfs, rp, b); }

EXPORT_SYM int access(const char* p, int m) {
    RP(rp, p); int rc = rawAccessAt(AT_FDCWD, rp, m);
    return (rc != 0 && mtermux_rs_is_container_parent_dir(rp)) ? 0 : rc;
}
EXPORT_SYM int faccessat(int dfd, const char* p, int m, int flags) {
    typedef int (*fn_t)(int, const char*, int, int);
    static fn_t fn = NULL; if (!fn) fn = (fn_t)dlsym(RTLD_NEXT, "faccessat");
    RP(rp, p); int rc = fn ? fn(dfd, rp, m, flags) : rawAccessAt(dfd, rp, m);
    return (rc != 0 && mtermux_rs_is_container_parent_dir(rp)) ? 0 : rc;
}

EXPORT_SYM int mkdirat(int dfd, const char* p, mode_t m) {
    RP(rp, p); int rc = (int)syscall(__NR_mkdirat, dfd, rp, m);
    if (rc != 0 && mtermux_rs_is_container_parent_dir(rp)) { errno = EEXIST; return -1; }
    return rc;
}
EXPORT_SYM int mkdir(const char* p, mode_t m) { return mkdirat(AT_FDCWD, p, m); }

EXPORT_SYM int unlinkat(int dfd, const char* p, int flags) {
    RP(rp, p);
    if ((flags & AT_REMOVEDIR) && mtermux_rs_is_container_parent_dir(rp)) return 0;
    int rc = (int)syscall(__NR_unlinkat, dfd, rp, flags);
    if (rc < 0 && (flags & AT_REMOVEDIR) && (errno == ENOTEMPTY || errno == EEXIST || errno == ENOENT) && mtermux_rs_is_dpkg_process()) {
        errno = 0; return 0;
    }
    return rc;
}
EXPORT_SYM int rmdir(const char* p) { return unlinkat(AT_FDCWD, p, AT_REMOVEDIR); }
EXPORT_SYM int unlink(const char* p) { return unlinkat(AT_FDCWD, p, 0); }

EXPORT_SYM int renameat2(int odfd, const char* op, int ndfd, const char* np, unsigned int flags) {
    RP(po, op); RP(pn, np);
    int rc = (int)syscall(__NR_renameat2, odfd, po, ndfd, pn, flags);
    if (rc == 0) patchIfRegAt(ndfd, pn);
    return rc;
}
EXPORT_SYM int rename(const char* op, const char* np) { return renameat2(AT_FDCWD, op, AT_FDCWD, np, 0); }
EXPORT_SYM int renameat(int odfd, const char* op, int ndfd, const char* np) { return renameat2(odfd, op, ndfd, np, 0); }

EXPORT_SYM int linkat(int odfd, const char* op, int ndfd, const char* np, int flags) {
    RP(po, op); RP(pn, np); return (int)syscall(__NR_linkat, odfd, po, ndfd, pn, flags);
}
EXPORT_SYM int link(const char* op, const char* np) { return linkat(AT_FDCWD, op, AT_FDCWD, np, 0); }

EXPORT_SYM int symlinkat(const char* t, int ndfd, const char* l) {
    RP(pt, t); RP(pl, l); return (int)syscall(__NR_symlinkat, pt, ndfd, pl);
}
EXPORT_SYM int symlink(const char* t, const char* l) { return symlinkat(t, AT_FDCWD, l); }

EXPORT_SYM ssize_t readlinkat(int dfd, const char* p, char* buf, size_t sz) {
    RP(rp, p); ssize_t rc = syscall(__NR_readlinkat, dfd, rp, buf, sz);
    patchReadlinkBuf(buf, rc); return rc;
}
EXPORT_SYM ssize_t readlink(const char* p, char* buf, size_t sz) { return readlinkat(AT_FDCWD, p, buf, sz); }

EXPORT_SYM char* realpath(const char* path, char* resolved) {
    typedef char* (*fn_t)(const char*, char*);
    static fn_t fn = NULL; if (!fn) fn = (fn_t)dlsym(RTLD_NEXT, "realpath");
    if (!path) { errno = EINVAL; return NULL; }
    RP(rp, path);
    if (fn) { char* r = fn(rp, resolved); if (r) return r; }
    if (rawAccessAt(AT_FDCWD, rp, F_OK) == 0 || mtermux_rs_is_container_parent_dir(rp)) {
        if (!resolved) return strdup(rp);
        strncpy(resolved, rp, PATH_MAX - 1); resolved[PATH_MAX - 1] = '\0'; return resolved;
    }
    return NULL;
}
EXPORT_SYM char* canonicalize_file_name(const char* path) { return realpath(path, NULL); }

EXPORT_SYM int chmod(const char* p, mode_t m) {
    RP(rp, p); int rc = (int)syscall(__NR_fchmodat, AT_FDCWD, rp, m, 0);
    return (rc != 0 && mtermux_rs_is_container_parent_dir(rp)) ? 0 : rc;
}
EXPORT_SYM int fchmodat(int dfd, const char* p, mode_t m, int flags) {
    typedef int (*fn_t)(int, const char*, mode_t, int);
    static fn_t fn = NULL; if (!fn) fn = (fn_t)dlsym(RTLD_NEXT, "fchmodat");
    RP(rp, p); int rc = fn ? fn(dfd, rp, m, flags) : (int)syscall(__NR_fchmodat, dfd, rp, m, 0);
    return (rc != 0 && mtermux_rs_is_container_parent_dir(rp)) ? 0 : rc;
}

EXPORT_SYM int fchownat(int dfd, const char* p, uid_t o, gid_t g, int flags) {
    RP(rp, p); int rc = (int)syscall(__NR_fchownat, dfd, rp, o, g, flags);
    return (rc != 0 && (errno == EPERM || errno == EACCES || mtermux_rs_is_container_parent_dir(rp))) ? 0 : rc;
}
EXPORT_SYM int chown(const char* p, uid_t o, gid_t g) { return fchownat(AT_FDCWD, p, o, g, 0); }
EXPORT_SYM int lchown(const char* p, uid_t o, gid_t g) { return fchownat(AT_FDCWD, p, o, g, AT_SYMLINK_NOFOLLOW); }

EXPORT_SYM int utimensat(int dfd, const char* p, const struct timespec t[2], int flags) {
    RP(rp, p); int rc = (int)syscall(__NR_utimensat, dfd, rp, t, flags);
    return (rc != 0 && (errno == EPERM || errno == EACCES || mtermux_rs_is_container_parent_dir(rp))) ? 0 : rc;
}
EXPORT_SYM int utimes(const char* p, const struct timeval t[2]) {
    typedef int (*fn_t)(const char*, const struct timeval*);
    static fn_t fn = NULL; if (!fn) fn = (fn_t)dlsym(RTLD_NEXT, "utimes");
    if (!fn) return 0;
    RP(rp, p); int rc = fn(rp, t);
    return (rc != 0 && (errno == EPERM || errno == EACCES || mtermux_rs_is_container_parent_dir(rp))) ? 0 : rc;
}
EXPORT_SYM int lutimes(const char* p, const struct timeval t[2]) {
    typedef int (*fn_t)(const char*, const struct timeval*);
    static fn_t fn = NULL; if (!fn) fn = (fn_t)dlsym(RTLD_NEXT, "lutimes");
    if (!fn) return 0;
    RP(rp, p); int rc = fn(rp, t);
    return (rc != 0 && (errno == EPERM || errno == EACCES || mtermux_rs_is_container_parent_dir(rp))) ? 0 : rc;
}
EXPORT_SYM int chdir(const char* p) { RP(rp, p); return (int)syscall(__NR_chdir, rp); }
