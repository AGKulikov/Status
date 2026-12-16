#ifndef NATRO_MARK_H
#define NATRO_MARK_H

// The 48-bit value is a visual reference, never an authentication token.
enum { MARK_LENGTH = 14, PROFILE_LIMIT = 2 * 1024 * 1024 };

static inline int mark_profile(const void *bytes, unsigned long length,
                               char label[MARK_LENGTH + 1]) {
    static const char hex[] = "0123456789ABCDEF";
    unsigned char digest[32];
    label[0] = 0;
    if (!bytes || !length || length > PROFILE_LIMIT ||
        !CC_SHA256(bytes, (unsigned int)length, digest)) return 0;
    unsigned j = 0;
    for (unsigned i = 0; i < 6; ++i) {
        if (i && !(i % 2)) label[j++] = ' ';
        label[j++] = hex[digest[i] >> 4];
        label[j++] = hex[digest[i] & 15];
    }
    label[j] = 0;
    return 1;
}
#endif
