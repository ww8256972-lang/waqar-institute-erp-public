#pragma once
// Host-side stub for the Android Bionic system_properties API, used only by
// CodeQL manual-mode -fsyntax-only builds on GitHub Ubuntu runners.
#ifdef __cplusplus
extern "C" {
#endif

#define PROP_VALUE_MAX 92

int __system_property_get(const char *name, char *value);

#ifdef __cplusplus
}
#endif
