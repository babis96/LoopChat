#!/usr/bin/env python3
"""Verify native recovery chain receipts; never infer live delivery."""
import argparse
import re
from pathlib import Path

COUNTS = {'renderer': 20, 'network': 20, 'renderer-resolved': 1, 'network-after-click': 20}
LOG = re.compile(r'^\s*\d\d-\d\d\s+\d\d:\d\d:\d\d\.\d+\s+\d+\s+\d+\s+I\s+LoopChatQA:\s+(.*)$')
STEP = re.compile(r'OWNED_RECOVERY_STEP (renderer|network|renderer-resolved|network-after-click) ([1-9]\d*)/([1-9]\d*) ([a-f0-9]{8}(?:-[a-f0-9]{4}){3}-[a-f0-9]{12})')
SUMMARY = re.compile(r'^\s*OK \((\d+) tests?\)\s*$', re.M)
FAILURE = re.compile(r'FAILURES!!!|INSTRUMENTATION_FAILED|Process crashed|INSTRUMENTATION_ABORTED')


def verify(instrumentation, logcat, mode):
    if mode not in COUNTS:
        raise ValueError('unsupported mode')
    count = COUNTS[mode]
    if FAILURE.search(instrumentation) or SUMMARY.findall(instrumentation) != ['1']:
        raise ValueError('expected one passing Android test')
    events = [m[1] for line in logcat.splitlines() if (m := LOG.fullmatch(line)) and m[1].startswith(('OWNED_RECOVERY_', 'RECOVERY_STARTUP_ISOLATED'))]
    if not events or events[0] != 'RECOVERY_STARTUP_ISOLATED_PASS' or any(e.startswith('RECOVERY_STARTUP_ISOLATED') for e in events[1:]):
        raise ValueError('missing, malformed, duplicate or late startup isolation receipt')
    events = events[1:]
    if len(events) != count + 1 or events[-1] != 'OWNED_RECOVERY_' + mode.upper().replace('-', '_') + '_PASS':
        raise ValueError('missing or duplicate recovery receipts')
    session = None
    for i, event in enumerate(events[:-1], 1):
        m = STEP.fullmatch(event)
        if not m or m[1] != mode or (int(m[2]), int(m[3])) != (i, count):
            raise ValueError(f'wrong recovery step {i}')
        if session is not None and m[4] != session:
            raise ValueError('changed session identity')
        session = m[4]
    return count


def self_test():
    prefix = '12-08 19:00:00.001  100  200 I LoopChatQA: '
    session = '12345678-1234-1234-1234-123456789abc'
    def chain(mode):
        count = COUNTS[mode]
        return '\n'.join([prefix + 'RECOVERY_STARTUP_ISOLATED_PASS'] + [prefix + f'OWNED_RECOVERY_STEP {mode} {i}/{count} {session}' for i in range(1, count+1)] + [prefix + f"OWNED_RECOVERY_{mode.upper().replace('-', '_')}_PASS"])
    t = 'OK (1 test)\n'
    for mode, count in COUNTS.items():
        assert verify(t, chain(mode), mode) == count
    log = chain('renderer')
    resolved = chain('renderer-resolved')
    postclick = chain('network-after-click')
    cases = [(t, log, 'network'), (t, log, 'invalid'), ('OK (2 tests)', log, 'renderer'), (t+t, log, 'renderer'), (t+'FAILURES!!!', log, 'renderer'), (t+'INSTRUMENTATION_ABORTED', log, 'renderer'), (t, '\n'.join(log.splitlines()[1:]), 'renderer'), (t, log+'\n'+log.splitlines()[0], 'renderer'), (t, log.replace(' 3/20 ', ' 2/20 '), 'renderer'), (t, log.replace(session, '87654321'+session[8:], 1), 'renderer'), (t, log.replace('I LoopChatQA:', 'I OtherTag:'), 'renderer'), (t, log.replace('OWNED_RECOVERY_RENDERER_PASS', 'OWNED_RECOVERY_RENDERER_PASS_SUFFIX'), 'renderer'), (t, '\n'.join([log.splitlines()[-1]]+log.splitlines()[:-1]), 'renderer'), (t, log.replace('renderer 7/20', 'network 7/20'), 'renderer'), (t, log.replace(' 5/20 ', ' 5/19 '), 'renderer'), (t, resolved.replace('1/1', '1/20'), 'renderer-resolved'), (t, resolved.replace('RENDERER_RESOLVED_PASS', 'RENDERER_PASS'), 'renderer-resolved'), (t, postclick, 'network'), (t, postclick.replace('network-after-click 9/20', 'network 9/20'), 'network-after-click'), (t, resolved.replace(session, 'not-a-uuid'), 'renderer-resolved'), (t, postclick+'\n'+resolved, 'network-after-click')]
    startup = log.splitlines()[0]
    lines = log.splitlines()
    cases += [
        (t, '\n'.join(lines[1:] + [startup]), 'renderer'),
        (t, log.replace('RECOVERY_STARTUP_ISOLATED_PASS', 'RECOVERY_STARTUP_ISOLATED_PASS_SUFFIX'), 'renderer'),
        (t, log.replace(startup, startup.replace('LoopChatQA:', 'OtherTag:')), 'renderer'),
        (t, log.replace(startup, 'echo RECOVERY_STARTUP_ISOLATED_PASS'), 'renderer'),
        (t, '\n'.join(lines[:1] + lines[2:]), 'renderer'),
        (t, '\n'.join(lines[:2] + lines[1:]), 'renderer'),
        (t, '\n'.join(lines[:2] + [startup] + lines[2:]), 'renderer'),
    ]
    for i, args in enumerate(cases, 1):
        try:
            verify(*args)
        except ValueError:
            continue
        raise AssertionError(f'negative case {i} accepted')
    print(f'PASS: {len(COUNTS)} positive and {len(cases)} negative synthetic recovery evidence cases')


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--self-test', action='store_true')
    parser.add_argument('--instrumentation', type=Path)
    parser.add_argument('--logcat', type=Path)
    parser.add_argument('--mode', choices=list(COUNTS))
    args = parser.parse_args()
    if args.self_test:
        self_test()
    else:
        if not (args.instrumentation and args.logcat and args.mode):
            parser.error('instrumentation, logcat and mode required')
        print(f'PASS: {verify(args.instrumentation.read_text(), args.logcat.read_text(), args.mode)} ordered native {args.mode} recovery receipts')
