#!/usr/bin/env python3
"""Independent verifier for the upgrade host transcript and Android logcat."""
import argparse
import re
from pathlib import Path

RECEIPT = re.compile(r'^\s*\d\d-\d\d\s+\d\d:\d\d:\d\d\.\d+\s+\d+\s+\d+\s+I\s+LoopChatQA:\s+(CLEAN_UPGRADE_SEED_PASS|CLEAN_UPGRADE_DATA_PRESERVED_PASS|CLEAN_UPGRADE_RELEASE_VARIANT_PASS|CLEAN_UPGRADE_PAUSED_LAUNCH_PASS) ([a-f0-9]{32})\s*$')
SUMMARY = re.compile(r'^OK \((\d+) tests?\)$')
FINAL = re.compile(r'^PASS: installed upgrade (\d+) -> (\d+); both token-bound Android fixture receipts$')
FAILURE = re.compile(r'FAILURES!!!|INSTRUMENTATION_FAILED|Process crashed|INSTRUMENTATION_ABORTED|^FAIL:', re.M)


def verify(transcript, logcat, require_release=False, require_launch=False):
    if require_launch and not require_release:
        raise ValueError('paused-launch gate requires release variant')
    if FAILURE.search(transcript):
        raise ValueError('failure in host transcript')
    events = []
    versions = []
    for line in transcript.splitlines():
        if line == 'Success':
            events.append('install')
        elif match := SUMMARY.fullmatch(line):
            events.append('test:' + match[1])
        elif match := FINAL.fullmatch(line):
            versions.append(tuple(map(int, match.groups())))
            events.append('final')
    if events != ['install', 'install', 'test:1', 'install', 'test:1', 'final']:
        raise ValueError('unexpected install/test receipt sequence')
    if len(versions) != 1 or not 1 <= versions[0][0] < versions[0][1] <= 2100000000:
        raise ValueError('invalid version transition')
    receipts = [m.groups() for line in logcat.splitlines() if (m := RECEIPT.fullmatch(line))]
    expected = ['CLEAN_UPGRADE_SEED_PASS', 'CLEAN_UPGRADE_DATA_PRESERVED_PASS']
    if require_release:
        expected.insert(1, 'CLEAN_UPGRADE_RELEASE_VARIANT_PASS')
    if require_launch:
        expected.insert(2, 'CLEAN_UPGRADE_PAUSED_LAUNCH_PASS')
    if [m[0] for m in receipts] != expected:
        raise ValueError('missing, duplicate or out-of-order Android receipts')
    if len({m[1] for m in receipts}) != 1:
        raise ValueError('different fixture tokens')
    return versions[0]


def self_test():
    t = 'Success\nSuccess\nOK (1 test)\nSuccess\nOK (1 test)\nPASS: installed upgrade 63 -> 64; both token-bound Android fixture receipts\n'
    p = '12-08 19:00:00.001  100  200 I LoopChatQA: '
    token = 'a' * 32
    seed = p + 'CLEAN_UPGRADE_SEED_PASS ' + token
    done = p + 'CLEAN_UPGRADE_DATA_PRESERVED_PASS ' + token
    log = seed + '\n' + done + '\n'
    assert verify(t, log) == (63, 64)
    assert verify(t.replace('63 -> 64', '63 -> 70'), log) == (63, 70)
    bad = [
        (t.replace('63 -> 64', '63 -> 63'), log),
        (t.replace('63 -> 64', '64 -> 63'), log),
        (t.replace('63 -> 64', '63 -> 2100000001'), log),
        (t.replace('OK (1 test)', 'OK (2 tests)', 1), log),
        (t.replace('Success\n', '', 1), log),
        ('Success\n' + t, log),
        (t + 'FAILURES!!!\n', log),
        (t + 'INSTRUMENTATION_ABORTED\n', log),
        (t + 'FAIL: failed install\n', log),
        (t.replace('PASS: installed upgrade', 'echo PASS: installed upgrade'), log),
        (t, seed),
        (t, done + '\n' + seed),
        (t, log + done),
        (t, seed + '\n' + done.replace(token, 'b' * 32)),
        (t, log.replace('I LoopChatQA:', 'I OtherTag:')),
        (t, log.replace('CLEAN_UPGRADE_DATA_PRESERVED_PASS', 'CLEAN_UPGRADE_DATA_PRESERVED_PASS_SUFFIX')),
        (t, 'echo ' + seed + '\n' + done),
    ]
    for i, args in enumerate(bad, 1):
        try:
            verify(*args)
        except ValueError:
            continue
        raise AssertionError(f'negative case {i} accepted')
    release = p + 'CLEAN_UPGRADE_RELEASE_VARIANT_PASS ' + token
    release_log = seed + '\n' + release + '\n' + done + '\n'
    assert verify(t, release_log, True) == (63, 64)
    release_bad = [(log, True), (release_log, False),
                   (seed + '\n' + done + '\n' + release, True),
                   (seed + '\n' + release.replace(token, 'b' * 32) + '\n' + done, True),
                   (seed + '\n' + release + '\n' + release + '\n' + done, True)]
    for raw, required in release_bad:
        try:
            verify(t, raw, required)
        except ValueError:
            continue
        raise AssertionError('invalid release evidence accepted')
    launch = p + 'CLEAN_UPGRADE_PAUSED_LAUNCH_PASS ' + token
    launch_log = seed + '\n' + release + '\n' + launch + '\n' + done + '\n'
    assert verify(t, launch_log, True, True) == (63, 64)
    launch_bad = [(release_log, True, True), (launch_log, True, False), (launch_log, False, True),
                  (launch_log.replace(launch, launch.replace(token, 'b' * 32)), True, True),
                  (launch_log.replace(launch + '\n' + done, done + '\n' + launch), True, True),
                  (launch_log.replace(launch, launch + '\n' + launch), True, True)]
    for raw, rel, first_launch in launch_bad:
        try:
            verify(t, raw, rel, first_launch)
        except ValueError:
            continue
        raise AssertionError('invalid paused launch evidence accepted')
    print(f'PASS: 4 positive and {len(bad)+len(release_bad)+len(launch_bad)} negative synthetic evidence cases')


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--self-test', action='store_true')
    parser.add_argument('--transcript', type=Path)
    parser.add_argument('--logcat', type=Path)
    parser.add_argument('--require-release', action='store_true')
    parser.add_argument('--require-launch', action='store_true')
    args = parser.parse_args()
    if args.self_test:
        self_test()
    else:
        if not (args.transcript and args.logcat):
            parser.error('both raw evidence files are required')
        old, new = verify(args.transcript.read_text(), args.logcat.read_text(), args.require_release, args.require_launch)
        print(f'PASS: upgrade {old} -> {new}, '+('four token-matched Android receipts including release and paused launch' if args.require_launch else 'three token-matched Android receipts including release variant' if args.require_release else 'two token-matched Android receipts'))
