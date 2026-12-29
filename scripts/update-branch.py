#!/usr/bin/env python3
"""Merge the base branch into the current branch, regenerate the generated regions and re-run the structural checks
(ADR-0218, decision 6).

Usage (from the repository root, on the branch of a pull request):
    python3 -I scripts/update-branch.py [--dry-run] [--base main] [--remote origin]

Standard library only, and git. The steps:
  1. configure the merge driver of the documents with generated regions in this clone (merge.lionengine-docs, see
     scripts/merge-docs.py and .gitattributes): it keeps the generated regions of the branch, never a union; and the
     driver of the generated files of the agent pack (merge.lionengine-pack, ADR-0405), which keeps the branch's file;
  2. fetch the base and merge it (a merge commit, never a rebase: nothing is force-pushed);
  3. regenerate the generated regions and the agent pack from the merged sources (scripts/generate-docs.py) and fold the result into
     the merge commit, unless the merge put into a region text that is neither the branch's, nor the base's, nor the
     generated one: that is a hand edit of a region (a branch written before ADR-0218 edits the tables by hand), which
     regenerating would lose; the script then lists the regions, regenerates nothing and exits with 1, for the edits
     to be ported to the sources;
  4. run scripts/check-docs.py, check-modules.py and check-provenance.py (check-api-index.py and the Maven build need
     compiled classes: the script says when the merge brought code, so that the tests of the modules
     both sides changed run before the push; the fast check builds the merge result, ADR-0602).
It never pushes. With --dry-run it merges in a temporary worktree, reports, and leaves the branch unchanged.

Exit codes: 0 merged (or already up to date) with every check passing; 1 merged, but a source is invalid or a check
fails (the merge commit stays, fix it in a new commit); 2 a real conflict: a file other than a generated region
conflicts (Java code, a source, a hand-written document); the merge is left in progress for an agent to resolve, or,
with --dry-run, only reported; 3 nothing done (uncommitted changes, detached HEAD, fetch failure).
"""
import importlib.util
import os
import re
import shutil
import subprocess
import sys
import tempfile

DRIVER = "lionengine-docs"
PACK_DRIVER = "lionengine-pack"
REGION = re.compile(r"^<!-- generated:begin ([a-z-]+).*?^<!-- generated:end \1 -->$", re.M | re.S)
CHECKS = ("check-docs.py", "check-modules.py", "check-provenance.py")
CODE = (".java", ".kts", "pom.xml", ".gradle", ".properties")


def git(*arguments, cwd=None, check=True):
    result = subprocess.run(["git", *arguments], cwd=cwd, capture_output=True, text=True, encoding="utf-8",
                            check=False)
    if check and result.returncode != 0:
        raise RuntimeError(f"git {' '.join(arguments)} failed: {result.stderr.strip() or result.stdout.strip()}")
    return result


def configure_driver(root):
    script = os.path.join(root, "scripts", "merge-docs.py")
    git("config", f"merge.{DRIVER}.name", "LionEngine documents with generated regions (ADR-0218)", cwd=root)
    git("config", f"merge.{DRIVER}.driver", f'python3 -I "{script}" %O %A %B %L %P', cwd=root)
    # The generated files of the agent pack (ADR-0405) are whole files: keep the branch's, regenerated after the merge.
    git("config", f"merge.{PACK_DRIVER}.name", "LionEngine agent pack, generated files (ADR-0405)", cwd=root)
    git("config", f"merge.{PACK_DRIVER}.driver", "true", cwd=root)


def load_generator(root):
    sys.dont_write_bytecode = True
    spec = importlib.util.spec_from_file_location("generate_docs", os.path.join(root, "scripts", "generate-docs.py"))
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def merge(worktree, target, message):
    """Merge target into the worktree; return (merged, conflicting files)."""
    result = git("merge", "--no-edit", "-m", message, target, cwd=worktree, check=False)
    if result.returncode == 0:
        return True, []
    conflicts = git("diff", "--name-only", "--diff-filter=U", cwd=worktree).stdout.split()
    if not conflicts:
        raise RuntimeError(f"git merge failed: {result.stderr.strip() or result.stdout.strip()}")
    return False, conflicts


def regions(text):
    return {match.group(1): match.group(0) for match in REGION.finditer(text)}


def hand_edits(worktree, before, target):
    """Return the regions whose merged text is neither the branch's, nor the base's, nor the generated one."""
    module = load_generator(worktree)
    found = []
    for parts, generator in module.GENERATORS:
        path = "/".join(parts)
        with open(os.path.join(worktree, *parts), encoding="utf-8") as handle:
            text = handle.read()
        try:
            generated = regions(module.regenerate(text, generator(worktree), path))
        except (module.SourceError, OSError):
            continue
        known = [regions(git("show", f"{commit}:{path}", cwd=worktree, check=False).stdout)
                 for commit in (before, target)]
        for name, body in regions(text).items():
            if body != generated.get(name) and all(body != side.get(name) for side in known):
                found.append(f"{path}: region {name}")
    return found


def regenerate(worktree, merge_commit):
    """Regenerate the regions; fold them into the merge commit (or a new commit). Return the source errors."""
    errors, changed = load_generator(worktree).run(worktree, False)
    if changed:
        git("add", "--", *changed, cwd=worktree)
        if merge_commit:
            git("commit", "--amend", "--no-edit", "--no-verify", cwd=worktree)
        else:
            git("commit", "-m", "docs: regenerate the generated regions", cwd=worktree)
        print("regenerated: " + ", ".join(changed))
    return errors


def run_checks(worktree):
    failed = []
    for check in CHECKS:
        result = subprocess.run([sys.executable, "-I", os.path.join("scripts", check)], cwd=worktree,
                                capture_output=True, text=True, encoding="utf-8", check=False)
        print(f"{check}: {result.stdout.strip().splitlines()[-1] if result.stdout.strip() else result.returncode}")
        if result.returncode != 0:
            failed.append(check)
            print(result.stdout.strip())
    return failed


def report_code(worktree, before):
    changed = git("diff", "--name-only", before, "HEAD", cwd=worktree).stdout.split()
    code = [path for path in changed if path.endswith(CODE)]
    if code:
        print(f"The merge brought {len(code)} code or build file(s): run the tests of the modules both sides changed and "
              "python3 -I scripts/check-api-index.py before the push.")


def update(worktree, target, message):
    before = git("rev-parse", "HEAD", cwd=worktree).stdout.strip()
    if git("merge-base", "--is-ancestor", target, "HEAD", cwd=worktree, check=False).returncode == 0:
        print("Already up to date with the base.")
        return 0
    merged, conflicts = merge(worktree, target, message)
    if not merged:
        print("Real conflict, to resolve by hand (the generated regions were merged by the driver):")
        for path in conflicts:
            print(f"  {path}")
        print("Resolve them, commit, then run python3 -I scripts/generate-docs.py and the checks.")
        return 2
    edited = hand_edits(worktree, before, target)
    if edited:
        print("Merged, but the merge put hand edits into generated regions; nothing was regenerated, since that would")
        print("lose them. Port them to the sources the begin line of each region names, then run")
        print("python3 -I scripts/generate-docs.py and the checks, and commit:")
        for region in edited:
            print(f"  {region}")
        return 1
    parents = git("rev-list", "--parents", "-n", "1", "HEAD", cwd=worktree).stdout.split()
    errors = regenerate(worktree, len(parents) == 3)
    for error in errors:
        print(f"  - {error}")
    failed = run_checks(worktree)
    report_code(worktree, before)
    if errors or failed:
        print("Merged, but the sources or the checks above need a fix, in a new commit.")
        return 1
    print("Merged without hand resolution; every structural check passes. Push when the build passes.")
    return 0


def main(arguments):
    dry_run = "--dry-run" in arguments
    options = {"--base": "main", "--remote": "origin"}
    rest = [argument for argument in arguments if argument != "--dry-run"]
    while rest:
        if len(rest) < 2 or rest[0] not in options:
            print(__doc__)
            return 3
        options[rest[0]] = rest[1]
        rest = rest[2:]
    try:
        root = git("rev-parse", "--show-toplevel").stdout.strip()
        if git("symbolic-ref", "-q", "HEAD", cwd=root, check=False).returncode != 0:
            print("Detached HEAD: check out the branch of the pull request first.")
            return 3
        if git("status", "--porcelain", "--untracked-files=no", cwd=root).stdout.strip():
            print("Uncommitted changes: commit or stash them first.")
            return 3
        configure_driver(root)
        git("fetch", options["--remote"], options["--base"], cwd=root)
        target = git("rev-parse", "FETCH_HEAD", cwd=root).stdout.strip()
        branch = git("symbolic-ref", "--short", "HEAD", cwd=root).stdout.strip()
        message = f"Merge {options['--base']} of {options['--remote']} into {branch}"
        if not dry_run:
            return update(root, target, message)
        folder = tempfile.mkdtemp(prefix="update-branch-")
        worktree = os.path.join(folder, "worktree")
        git("worktree", "add", "--detach", worktree, "HEAD", cwd=root)
        try:
            git("checkout", "-q", "-b", f"update-branch-dry-run-{os.getpid()}", cwd=worktree)
            code = update(worktree, target, message)
            print("Dry run: the branch is unchanged.")
            return code
        finally:
            git("worktree", "remove", "--force", worktree, cwd=root, check=False)
            branch = f"update-branch-dry-run-{os.getpid()}"
            git("branch", "-D", branch, cwd=root, check=False)
            shutil.rmtree(folder, ignore_errors=True)
    except RuntimeError as error:
        print(error)
        return 3


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
