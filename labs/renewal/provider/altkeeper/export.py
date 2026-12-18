"""Private Linux adapter. stdout is exclusively one raw CMS, or empty on failure."""
import argparse
import fcntl
import os
from pathlib import Path
import resource
import stat
import subprocess
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from serve import APP, MAX_PROFILE, TEAM, check_target, require

TIMEOUT = 40


def private(path, directory=False):
    info = path.lstat()
    require(info.st_uid == os.geteuid() and not info.st_mode & 0o077)
    if directory:
        require(stat.S_ISDIR(info.st_mode))
    else:
        require(stat.S_ISREG(info.st_mode) and info.st_nlink == 1 and info.st_size > 0)


def export(binary, account_dir, team, bundle, timeout=TIMEOUT):
    require(TEAM.fullmatch(team) and bundle in (APP, APP + "." + team))
    require(binary.is_absolute() and account_dir.is_absolute())
    info = binary.lstat()
    require(stat.S_ISREG(info.st_mode) and info.st_uid in (0, os.geteuid())
            and not info.st_mode & 0o022)
    private(account_dir, True)
    private(account_dir / "account.json")
    state = account_dir / "state"
    private(state, True)
    private(state / "anisette_state")
    private(state / "anisette-effective-url")
    if os.path.lexists(state / "anisette-url"):
        private(state / "anisette-url")

    # One exporter per account. No inherited proxy/debug/server credentials.
    # The URL is validated against the effective URL stored by AltKeeper in Rust.
    env = {"PATH": "/usr/bin:/bin"}
    if os.environ.get("ALTKEEPER_ANISETTE_URL"):
        env["ALTKEEPER_ANISETTE_URL"] = os.environ["ALTKEEPER_ANISETTE_URL"]
    directory = os.open(account_dir, os.O_RDONLY | os.O_DIRECTORY | os.O_NOFOLLOW)
    try:
        fcntl.flock(directory, fcntl.LOCK_EX | fcntl.LOCK_NB)
        with os.fdopen(os.memfd_create("natro-profile"), "w+b") as out:
            descriptor = out.fileno()
            subprocess.run(
                [binary, account_dir, team, bundle, str(descriptor)],
                pass_fds=(descriptor,), cwd=account_dir, env=env, umask=0o077,
                stdin=subprocess.DEVNULL, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL,
                check=True, timeout=timeout,
            )
            require(0 < os.fstat(descriptor).st_size <= MAX_PROFILE)
            out.seek(0)
            data = out.read(MAX_PROFILE + 1)
    finally:
        os.close(directory)
    check_target(data, team, bundle)
    return data


class Arguments(argparse.ArgumentParser):
    def error(self, message):
        self.exit(2)


def main():
    parser = Arguments(add_help=False, allow_abbrev=False)
    parser.add_argument("--binary", type=Path, required=True)
    parser.add_argument("--account-dir", type=Path, required=True)
    parser.add_argument("--team", required=True)
    parser.add_argument("--bundle", required=True)
    args = parser.parse_args()
    try:
        resource.setrlimit(resource.RLIMIT_CORE, (0, 0))
        profile = export(**vars(args))
        sys.stdout.buffer.write(profile)
        sys.stdout.buffer.flush()
        return 0
    except Exception:
        # Never print decoder diagnostics, credential paths, 2FA or profile data.
        return 1


if __name__ == "__main__":
    sys.exit(main())
