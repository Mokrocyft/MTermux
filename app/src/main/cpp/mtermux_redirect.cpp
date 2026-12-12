// Thin LD_PRELOAD syscall/libc trampoline for MTermux.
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

namespace {

constexpr const char OLD_FILES_16[] = "com.termux/files";
constexpr const char NEW_FILES_16[] = "com.mtermux/file";
constexpr const char OLD_CACHE_16[] = "com.termux/cache";
constexpr const char NEW_CACHE_16[] = "com.mtermux/cach";
constexpr const char USR_SH_PATH[]  = "/data/data/com.mtermux/file/usr/bin/sh";

struct PathBuf {
    char buf[4096];
    const char* ptr;
    explicit PathBuf(const char* in) noexcept : ptr(in) {
        if (in && in[0] && mtermux_rs_redirect_resolve_path(in, buf, sizeof(buf))) {
            ptr = buf;
        }
    }
};

struct VaArgs {
    char* stack[128];
    char** data = stack;
    size_t len = 0, cap = 128;
    void push(char* p) noexcept {
        if (len == cap) {
            size_t ncap = cap * 2;
            char** nd = static_cast<char**>(malloc(ncap * sizeof(char*)));
            if (!nd) return;
            memcpy(nd, data, len * sizeof(char*));
            if (data != stack) free(data);
            data = nd;
            cap = ncap;
        }
        data[len++] = p;
    }
    ~VaArgs() { if (data != stack) free(data); }
};

static inline int rawAccessAt(int dirfd, const char* path, int mode) noexcept {
    return static_cast<int>(syscall(__NR_faccessat, dirfd, path, mode, 0));
}

static inline int rawOpenAt(int dirfd, const char* path, int flags, mode_t mode) noexcept {
    return static_cast<int>(syscall(__NR_openat, dirfd, path, flags, mode));
}

static inline void fillSyntheticDirStat(struct stat* st) noexcept {
    if (!st) return;
    memset(st, 0, sizeof(*st));
    st->st_mode = S_IFDIR | 0700;
    st->st_nlink = 2;
    st->st_uid = getuid();
    st->st_gid = getgid();
    st->st_blksize = 4096;
}

static inline void patchIfRegAt(int dirfd, const char* path) noexcept {
    if (!path) return;
    struct stat st{};
    if (syscall(__NR_newfstatat, dirfd, path, &st, AT_SYMLINK_NOFOLLOW) == 0 &&
        S_ISREG(st.st_mode) && st.st_size >= 16 && st.st_size <= 64 * 1024 * 1024) {
        mtermux_rs_redirect_patch_file_at(dirfd, path, static_cast<uint32_t>(st.st_mode & 07777), static_cast<size_t>(st.st_size));
    }
}

static inline void patchReadlinkBuf(char* buf, ssize_t rc) noexcept {
    if (rc >= 16) {
        mtermux_rs_replace_all_16(reinterpret_cast<uint8_t*>(buf), static_cast<size_t>(rc),
            reinterpret_cast<const uint8_t*>(OLD_FILES_16), reinterpret_cast<const uint8_t*>(NEW_FILES_16));
        mtermux_rs_replace_all_16(reinterpret_cast<uint8_t*>(buf), static_cast<size_t>(rc),
            reinterpret_cast<const uint8_t*>(OLD_CACHE_16), reinterpret_cast<const uint8_t*>(NEW_CACHE_16));
    }
}

} // namespace

extern "C" {

#define EXPORT_SYM __attribute__((visibility("default")))

EXPORT_SYM int execve(const char* filename, char* const argv[], char* const envp[]) {
    PathBuf pb(filename);
    patchIfRegAt(AT_FDCWD, pb.ptr);
    return mtermux_rs_redirect_exec_resolved(filename, argv, envp);
}
EXPORT_SYM int execv(const char* filename, char* const argv[]) { return execve(filename, argv, environ); }
EXPORT_SYM int execvpe(const char* file, char* const argv[], char* const envp[]) {
    return mtermux_rs_redirect_exec_path(file, argv, envp);
}
EXPORT_SYM int execvp(const char* file, char* const argv[]) { return execvpe(file, argv, environ); }

EXPORT_SYM int execl(const char* path, const char* arg0, ...) {
    VaArgs args; args.push(const_cast<char*>(arg0));
    va_list ap; va_start(ap, arg0);
    for (char* next = nullptr; (next = va_arg(ap, char*)) != nullptr; ) args.push(next);
    va_end(ap); args.push(nullptr);
    return execve(path, args.data, environ);
}

EXPORT_SYM int execlp(const char* file, const char* arg0, ...) {
    VaArgs args; args.push(const_cast<char*>(arg0));
    va_list ap; va_start(ap, arg0);
    for (char* next = nullptr; (next = va_arg(ap, char*)) != nullptr; ) args.push(next);
    va_end(ap); args.push(nullptr);
    return execvpe(file, args.data, environ);
}

EXPORT_SYM int execle(const char* path, const char* arg0, ...) {
    VaArgs args; args.push(const_cast<char*>(arg0));
    va_list ap; va_start(ap, arg0);
    for (char* next = nullptr; (next = va_arg(ap, char*)) != nullptr; ) args.push(next);
    char* const* envp = va_arg(ap, char* const*);
    va_end(ap); args.push(nullptr);
    return execve(path, args.data, envp);
}

EXPORT_SYM int system(const char* command) {
    if (!command) return 1;
    pid_t pid = fork();
    if (pid < 0) return -1;
    if (pid == 0) {
        const char* sh = (rawAccessAt(AT_FDCWD, USR_SH_PATH, R_OK) == 0) ? USR_SH_PATH : "/system/bin/sh";
        char* argv[] = { const_cast<char*>("sh"), const_cast<char*>("-c"), const_cast<char*>(command), nullptr };
        mtermux_rs_redirect_exec_resolved(sh, argv, environ);
        _exit(127);
    }
    int status = 0;
    while (waitpid(pid, &status, 0) < 0) { if (errno != EINTR) return -1; }
    return status;
}

#define EXTRACT_OPEN_MODE(flags) mode_t mode = 0; if ((flags & O_CREAT) || ((flags & O_TMPFILE) == O_TMPFILE)) { va_list ap; va_start(ap, flags); mode = static_cast<mode_t>(va_arg(ap, int)); va_end(ap); }
EXPORT_SYM int open(const char* p, int flags, ...) { EXTRACT_OPEN_MODE(flags); PathBuf pb(p); return rawOpenAt(AT_FDCWD, pb.ptr, flags, mode); }
EXPORT_SYM int open64(const char* p, int flags, ...) { EXTRACT_OPEN_MODE(flags); PathBuf pb(p); return rawOpenAt(AT_FDCWD, pb.ptr, flags, mode); }
EXPORT_SYM int openat(int dfd, const char* p, int flags, ...) { EXTRACT_OPEN_MODE(flags); PathBuf pb(p); return rawOpenAt(dfd, pb.ptr, flags, mode); }
EXPORT_SYM int openat64(int dfd, const char* p, int flags, ...) { EXTRACT_OPEN_MODE(flags); PathBuf pb(p); return rawOpenAt(dfd, pb.ptr, flags, mode); }

EXPORT_SYM FILE* fopen(const char* p, const char* m) {
    using fn_t = FILE* (*)(const char*, const char*);
    static auto fn = reinterpret_cast<fn_t>(dlsym(RTLD_NEXT, "fopen"));
    PathBuf pb(p); return fn ? fn(pb.ptr, m) : nullptr;
}
EXPORT_SYM FILE* fopen64(const char* p, const char* m) {
    using fn_t = FILE* (*)(const char*, const char*);
    static auto fn = reinterpret_cast<fn_t>(dlsym(RTLD_NEXT, "fopen64"));
    if (!fn) fn = reinterpret_cast<fn_t>(dlsym(RTLD_NEXT, "fopen"));
    PathBuf pb(p); return fn ? fn(pb.ptr, m) : nullptr;
}
EXPORT_SYM DIR* opendir(const char* name) {
    using fn_t = DIR* (*)(const char*);
    static auto fn = reinterpret_cast<fn_t>(dlsym(RTLD_NEXT, "opendir"));
    PathBuf pb(name); return fn ? fn(pb.ptr) : nullptr;
}

EXPORT_SYM int fstatat(int dfd, const char* p, struct stat* st, int flags) {
    PathBuf pb(p);
    int rc = static_cast<int>(syscall(__NR_newfstatat, dfd, pb.ptr, st, flags));
    if (rc != 0 && mtermux_rs_is_container_parent_dir(pb.ptr)) { fillSyntheticDirStat(st); return 0; }
    return rc;
}
EXPORT_SYM int stat(const char* p, struct stat* st) { return fstatat(AT_FDCWD, p, st, 0); }
EXPORT_SYM int stat64(const char* p, struct stat64* st) { return stat(p, reinterpret_cast<struct stat*>(st)); }
EXPORT_SYM int lstat(const char* p, struct stat* st) { return fstatat(AT_FDCWD, p, st, AT_SYMLINK_NOFOLLOW); }
EXPORT_SYM int lstat64(const char* p, struct stat64* st) { return lstat(p, reinterpret_cast<struct stat*>(st)); }
EXPORT_SYM int fstatat64(int dfd, const char* p, struct stat64* st, int flags) { return fstatat(dfd, p, reinterpret_cast<struct stat*>(st), flags); }

EXPORT_SYM int statvfs(const char* p, struct statvfs* b) {
    using fn_t = int (*)(const char*, struct statvfs*);
    static auto fn = reinterpret_cast<fn_t>(dlsym(RTLD_NEXT, "statvfs"));
    PathBuf pb(p); if (!fn) { errno = ENOSYS; return -1; } return fn(pb.ptr, b);
}
EXPORT_SYM int statvfs64(const char* p, struct statvfs64* b) {
    using fn_t = int (*)(const char*, struct statvfs64*);
    static auto fn = reinterpret_cast<fn_t>(dlsym(RTLD_NEXT, "statvfs64"));
    if (!fn) fn = reinterpret_cast<fn_t>(dlsym(RTLD_NEXT, "statvfs"));
    PathBuf pb(p); if (!fn) { errno = ENOSYS; return -1; } return fn(pb.ptr, b);
}
EXPORT_SYM int statfs(const char* p, struct statfs* b) { PathBuf pb(p); return static_cast<int>(syscall(__NR_statfs, pb.ptr, b)); }
EXPORT_SYM int statfs64(const char* p, struct statfs64* b) { PathBuf pb(p); return static_cast<int>(syscall(__NR_statfs, pb.ptr, b)); }

EXPORT_SYM int access(const char* p, int m) {
    PathBuf pb(p); int rc = rawAccessAt(AT_FDCWD, pb.ptr, m);
    return (rc != 0 && mtermux_rs_is_container_parent_dir(pb.ptr)) ? 0 : rc;
}
EXPORT_SYM int faccessat(int dfd, const char* p, int m, int flags) {
    using fn_t = int (*)(int, const char*, int, int);
    static auto fn = reinterpret_cast<fn_t>(dlsym(RTLD_NEXT, "faccessat"));
    PathBuf pb(p); int rc = fn ? fn(dfd, pb.ptr, m, flags) : rawAccessAt(dfd, pb.ptr, m);
    return (rc != 0 && mtermux_rs_is_container_parent_dir(pb.ptr)) ? 0 : rc;
}

EXPORT_SYM int mkdirat(int dfd, const char* p, mode_t m) {
    PathBuf pb(p); int rc = static_cast<int>(syscall(__NR_mkdirat, dfd, pb.ptr, m));
    if (rc != 0 && mtermux_rs_is_container_parent_dir(pb.ptr)) { errno = EEXIST; return -1; }
    return rc;
}
EXPORT_SYM int mkdir(const char* p, mode_t m) { return mkdirat(AT_FDCWD, p, m); }

EXPORT_SYM int unlinkat(int dfd, const char* p, int flags) {
    PathBuf pb(p);
    if ((flags & AT_REMOVEDIR) && mtermux_rs_is_container_parent_dir(pb.ptr)) return 0;
    int rc = static_cast<int>(syscall(__NR_unlinkat, dfd, pb.ptr, flags));
    if (rc < 0 && (flags & AT_REMOVEDIR) && (errno == ENOTEMPTY || errno == EEXIST || errno == ENOENT) && mtermux_rs_is_dpkg_process()) {
        errno = 0; return 0;
    }
    return rc;
}
EXPORT_SYM int rmdir(const char* p) { return unlinkat(AT_FDCWD, p, AT_REMOVEDIR); }
EXPORT_SYM int unlink(const char* p) { return unlinkat(AT_FDCWD, p, 0); }

EXPORT_SYM int renameat2(int odfd, const char* op, int ndfd, const char* np, unsigned int flags) {
    PathBuf po(op), pn(np);
    int rc = static_cast<int>(syscall(__NR_renameat2, odfd, po.ptr, ndfd, pn.ptr, flags));
    if (rc == 0) patchIfRegAt(ndfd, pn.ptr);
    return rc;
}
EXPORT_SYM int rename(const char* op, const char* np) { return renameat2(AT_FDCWD, op, AT_FDCWD, np, 0); }
EXPORT_SYM int renameat(int odfd, const char* op, int ndfd, const char* np) { return renameat2(odfd, op, ndfd, np, 0); }

EXPORT_SYM int linkat(int odfd, const char* op, int ndfd, const char* np, int flags) {
    PathBuf po(op), pn(np); return static_cast<int>(syscall(__NR_linkat, odfd, po.ptr, ndfd, pn.ptr, flags));
}
EXPORT_SYM int link(const char* op, const char* np) { return linkat(AT_FDCWD, op, AT_FDCWD, np, 0); }

EXPORT_SYM int symlinkat(const char* t, int ndfd, const char* l) {
    PathBuf pt(t), pl(l); return static_cast<int>(syscall(__NR_symlinkat, pt.ptr, ndfd, pl.ptr));
}
EXPORT_SYM int symlink(const char* t, const char* l) { return symlinkat(t, AT_FDCWD, l); }

EXPORT_SYM ssize_t readlinkat(int dfd, const char* p, char* buf, size_t sz) {
    PathBuf pb(p); ssize_t rc = syscall(__NR_readlinkat, dfd, pb.ptr, buf, sz);
    patchReadlinkBuf(buf, rc); return rc;
}
EXPORT_SYM ssize_t readlink(const char* p, char* buf, size_t sz) { return readlinkat(AT_FDCWD, p, buf, sz); }

EXPORT_SYM char* realpath(const char* path, char* resolved) {
    using fn_t = char* (*)(const char*, char*);
    static auto fn = reinterpret_cast<fn_t>(dlsym(RTLD_NEXT, "realpath"));
    if (!path) { errno = EINVAL; return nullptr; }
    PathBuf pb(path);
    if (fn) { if (char* r = fn(pb.ptr, resolved)) return r; }
    if (rawAccessAt(AT_FDCWD, pb.ptr, F_OK) == 0 || mtermux_rs_is_container_parent_dir(pb.ptr)) {
        if (!resolved) return strdup(pb.ptr);
        strncpy(resolved, pb.ptr, PATH_MAX - 1); resolved[PATH_MAX - 1] = '\0'; return resolved;
    }
    return nullptr;
}
EXPORT_SYM char* canonicalize_file_name(const char* path) { return realpath(path, nullptr); }

EXPORT_SYM int chmod(const char* p, mode_t m) {
    PathBuf pb(p); int rc = static_cast<int>(syscall(__NR_fchmodat, AT_FDCWD, pb.ptr, m, 0));
    return (rc != 0 && mtermux_rs_is_container_parent_dir(pb.ptr)) ? 0 : rc;
}
EXPORT_SYM int fchmodat(int dfd, const char* p, mode_t m, int flags) {
    using fn_t = int (*)(int, const char*, mode_t, int);
    static auto fn = reinterpret_cast<fn_t>(dlsym(RTLD_NEXT, "fchmodat"));
    PathBuf pb(p); int rc = fn ? fn(dfd, pb.ptr, m, flags) : static_cast<int>(syscall(__NR_fchmodat, dfd, pb.ptr, m, 0));
    return (rc != 0 && mtermux_rs_is_container_parent_dir(pb.ptr)) ? 0 : rc;
}

EXPORT_SYM int fchownat(int dfd, const char* p, uid_t o, gid_t g, int flags) {
    PathBuf pb(p); int rc = static_cast<int>(syscall(__NR_fchownat, dfd, pb.ptr, o, g, flags));
    return (rc != 0 && (errno == EPERM || errno == EACCES || mtermux_rs_is_container_parent_dir(pb.ptr))) ? 0 : rc;
}
EXPORT_SYM int chown(const char* p, uid_t o, gid_t g) { return fchownat(AT_FDCWD, p, o, g, 0); }
EXPORT_SYM int lchown(const char* p, uid_t o, gid_t g) { return fchownat(AT_FDCWD, p, o, g, AT_SYMLINK_NOFOLLOW); }

EXPORT_SYM int utimensat(int dfd, const char* p, const struct timespec t[2], int flags) {
    PathBuf pb(p); int rc = static_cast<int>(syscall(__NR_utimensat, dfd, pb.ptr, t, flags));
    return (rc != 0 && (errno == EPERM || errno == EACCES || mtermux_rs_is_container_parent_dir(pb.ptr))) ? 0 : rc;
}
EXPORT_SYM int utimes(const char* p, const struct timeval t[2]) {
    using fn_t = int (*)(const char*, const struct timeval*);
    static auto fn = reinterpret_cast<fn_t>(dlsym(RTLD_NEXT, "utimes"));
    if (!fn) return 0;
    PathBuf pb(p); int rc = fn(pb.ptr, t);
    return (rc != 0 && (errno == EPERM || errno == EACCES || mtermux_rs_is_container_parent_dir(pb.ptr))) ? 0 : rc;
}
EXPORT_SYM int lutimes(const char* p, const struct timeval t[2]) {
    using fn_t = int (*)(const char*, const struct timeval*);
    static auto fn = reinterpret_cast<fn_t>(dlsym(RTLD_NEXT, "lutimes"));
    if (!fn) return 0;
    PathBuf pb(p); int rc = fn(pb.ptr, t);
    return (rc != 0 && (errno == EPERM || errno == EACCES || mtermux_rs_is_container_parent_dir(pb.ptr))) ? 0 : rc;
}
EXPORT_SYM int chdir(const char* p) { PathBuf pb(p); return static_cast<int>(syscall(__NR_chdir, pb.ptr)); }

} // extern "C"
