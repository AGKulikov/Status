"""Minimal symbol contracts for the portable (non-Xcode) LLVM build.

These are link-time names only. No framework, SDK, or runtime shim is packaged.
Unexpected imports must fail the link. The iPhone provides all implementations.
"""
from pathlib import Path
import sys

FRAMEWORKS = "/System/Library/Frameworks/"
UIKIT = FRAMEWORKS + "UIKit.framework/UIKit"
FOUNDATION = FRAMEWORKS + "Foundation.framework/Foundation"
CORE = FRAMEWORKS + "CoreFoundation.framework/CoreFoundation"
SYSTEM = "/usr/lib/libSystem.B.dylib"
OBJC = "/usr/lib/libobjc.A.dylib"


def classes(names):
    return ["_OBJC_CLASS_$_" + name for name in names.split()]


CONTRACTS = {
    SYSTEM: ["_CC_SHA256", "___stack_chk_fail", "___stack_chk_guard", "dyld_stub_binder"],
    OBJC: ["__objc_empty_cache", "_OBJC_METACLASS_$_NSObject"] +
          ["_objc_" + suffix for suffix in (
              "alloc alloc_init autoreleasePoolPop autoreleasePoolPush autoreleaseReturnValue "
              "msgSend msgSendSuper2 release retain retainAutoreleasedReturnValue "
              "setProperty_nonatomic_copy storeStrong"
          ).split()],
    CORE: ["___CFConstantStringClassReference"],
    FOUNDATION: ["_NSStringFromClass"] +
                classes("NSArray NSBundle NSData NSDate NSDictionary NSNumber NSString"),
    UIKIT: ["_UIApplicationMain", "_UIPasteboardOptionExpirationDate", "_UIPasteboardOptionLocalOnly",
            "_OBJC_METACLASS_$_UIResponder", "_OBJC_METACLASS_$_UIViewController"] +
           classes("UIButton UIColor UIFont UIFontMetrics UILabel UIPasteboard UIResponder "
                   "UIScrollView UIStackView UIViewController UIWindow UIWindowScene"),
}


def write_stubs(path):
    for name, symbols in CONTRACTS.items():
        (path / (Path(name).name + ".tbd")).write_text(
            "--- !tapi-tbd\n"
            "tbd-version: 4\n"
            "targets: [ arm64-ios ]\n"
            f"install-name: '{name}'\n"
            "exports:\n"
            "  - targets: [ arm64-ios ]\n"
            f"    symbols: {symbols!r}\n"
            "...\n", encoding="ascii")


if __name__ == "__main__":
    write_stubs(Path(sys.argv[1]))
