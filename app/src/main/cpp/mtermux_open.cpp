#include <errno.h>
#include <fcntl.h>
#include <signal.h>
#include <string.h>
#include <unistd.h>
#include <string>

static void writeAll(int fd, const char* data, size_t len) noexcept {
    size_t off = 0;
    while (off < len) {
        ssize_t n = write(fd, data + off, len - off);
        if (n < 0) {
            if (errno == EINTR) continue;
            break;
        }
        if (n == 0) break;
        off += static_cast<size_t>(n);
    }
}

int main(int argc, char* argv[]) {
    signal(SIGPIPE, SIG_IGN);

    const char* rawUrl = nullptr;
    for (int i = 1; i < argc; ++i) {
        if (!argv[i]) continue;
        if (strcmp(argv[i], "--") == 0) {
            if (i + 1 < argc) rawUrl = argv[i + 1];
            break;
        }
        if (argv[i][0] == '-') continue;
        rawUrl = argv[i];
        break;
    }
    if (!rawUrl || !rawUrl[0]) {
        const char msg[] = "Usage: termux-open-url <url>\n";
        writeAll(STDERR_FILENO, msg, sizeof(msg) - 1);
        return 1;
    }

    // Strip all ASCII control bytes (< 0x20 and 0x7F) to prevent OSC/BEL/ESC terminal injection
    std::string sanitized;
    sanitized.reserve(strlen(rawUrl));
    for (const unsigned char* p = reinterpret_cast<const unsigned char*>(rawUrl); *p; ++p) {
        if (*p >= 0x20 && *p != 0x7F) {
            sanitized.push_back(static_cast<char>(*p));
        }
    }
    if (sanitized.empty() || sanitized.size() > 8192) {
        const char msg[] = "Error: invalid URL\n";
        writeAll(STDERR_FILENO, msg, sizeof(msg) - 1);
        return 1;
    }

    std::string seq = "\x1b]777;open;" + sanitized + "\x07";
    int ttyFd = open("/dev/tty", O_WRONLY | O_CLOEXEC);
    if (ttyFd >= 0) {
        writeAll(ttyFd, seq.data(), seq.size());
        close(ttyFd);
    } else {
        writeAll(STDOUT_FILENO, seq.data(), seq.size());
    }
    return 0;
}
