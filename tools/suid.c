#define _GNU_SOURCE
#include <stdio.h>
#include <stdlib.h>
#include <unistd.h>

/*
 * Minimal privilege-drop wrapper for running app_process / pm under uid 1000 or 2000
 * from a uid=0 GhostLock shell (after switching SELinux context to u:r:shell:s0).
 * Usage: suid <uid> <gid> <command> [args...]
 */
int main(int argc, char **argv) {
    if (argc < 4) {
        fprintf(stderr, "Usage: %s <uid> <gid> <cmd> [args...]\n", argc > 0 ? argv[0] : "suid");
        return 1;
    }
    uid_t uid = (uid_t)atoi(argv[1]);
    gid_t gid = (gid_t)atoi(argv[2]);
    if (setresgid(gid, gid, gid) != 0) {
        perror("setresgid");
        return 1;
    }
    if (setresuid(uid, uid, uid) != 0) {
        perror("setresuid");
        return 1;
    }
    execvp(argv[3], &argv[3]);
    perror("execvp");
    return 127;
}
