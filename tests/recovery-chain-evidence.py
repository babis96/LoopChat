#!/usr/bin/env python3
"""Verify native recovery chain receipts; never infer live delivery."""
import argparse
import re
from pathlib import Path

LOG = re.compile(r'^\s*\d\d-\d\d\s+\d\d:\d\d:\d\d\.\d+\s+\d+\s+\d+\s+I\s+LoopChatQA:\s+(.*)$')
STEP = re.compile(r'OWNED_RECOVERY_STEP (renderer|network) ([1-9]\d*)/20 ([a-f0-9]{8}(?:-[a-f0-9]{4}){3}-[a-f0-9]{12})')
SUMMARY = re.compile(r'^\s*OK \((\d+) tests?\)\s*$', re.M)
FAILURE = re.compile(r'FAILURES!!!|INSTRUMENTATION_FAILED|Process crashed|INSTRUMENTATION_ABORTED')


def verify(instrumentation, logcat, mode):
    if mode not in ('renderer', 'network'):
        raise ValueError('unsupported mode')
    if FAILURE.search(instrumentation) or SUMMARY.findall(instrumentation) != ['1']:
        raise ValueError('expected one passing Android test')
    events = [m[1] for line in logcat.splitlines() if (m := LOG.fullmatch(line)) and m[1].startswith('OWNED_RECOVERY_')]
    if len(events) != 21 or events[-1] != 'OWNED_RECOVERY_' + mode.upper() + '_PASS':
        raise ValueError('missing or duplicate recovery receipts')
    session = None
    for i, event in enumerate(events[:-1], 1):
        m = STEP.fullmatch(event)
        if not m or m[1] != mode or int(m[2]) != i:
            raise ValueError(f'wrong recovery step {i}')
        if session is not None and m[3] != session:
            raise ValueError('changed session identity')
        session = m[3]
    return 20


def self_test():
    prefix = '12-08 19:00:00.001  100  200 I LoopChatQA: '
    session = '12345678-1234-1234-1234-123456789abc'
    def chain(mode):
        return '\n'.join([prefix + f'OWNED_RECOVERY_STEP {mode} {i}/20 {session}' for i in range(1, 21)] + [prefix + f'OWNED_RECOVERY_{mode.upper()}_PASS'])
    t = 'OK (1 test)\n'
    log = chain('renderer')
    assert verify(t, log, 'renderer') == 20
    assert verify(t, chain('network'), 'network') == 20
    cases = [(t, log, 'network'), (t, log, 'invalid'), ('OK (2 tests)', log, 'renderer'), (t+t, log, 'renderer'), (t+'FAILURES!!!', log, 'renderer'), (t+'INSTRUMENTATION_ABORTED', log, 'renderer'), (t, '\n'.join(log.splitlines()[1:]), 'renderer'), (t, log+'\n'+log.splitlines()[0], 'renderer'), (t, log.replace(' 3/20 ', ' 2/20 '), 'renderer'), (t, log.replace(session, '87654321'+session[8:], 1), 'renderer'), (t, log.replace('I LoopChatQA:', 'I OtherTag:'), 'renderer'), (t, log.replace('OWNED_RECOVERY_RENDERER_PASS', 'OWNED_RECOVERY_RENDERER_PASS_SUFFIX'), 'renderer'), (t, '\n'.join([log.splitlines()[-1]]+log.splitlines()[:-1]), 'renderer'), (t, log.replace('renderer 7/20', 'network 7/20'), 'renderer'), (t, log.replace(' 5/20 ', ' 5/19 '), 'renderer')]
    for i, args in enumerate(cases, 1):
        try:
            verify(*args)
        except ValueError:
            continue
        raise AssertionError(f'negative case {i} accepted')
    print(f'PASS: 2 positive and {len(cases)} negative synthetic recovery evidence cases')


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--self-test', action='store_true')
    parser.add_argument('--instrumentation', type=Path)
    parser.add_argument('--logcat', type=Path)
    parser.add_argument('--mode', choices=['renderer', 'network'])
    args = parser.parse_args()
    if args.self_test:
        self_test()
    else:
        if not (args.instrumentation and args.logcat and args.mode):
            parser.error('instrumentation, logcat and mode required')
        print(f'PASS: {verify(args.instrumentation.read_text(), args.logcat.read_text(), args.mode)} ordered native {args.mode} recovery receipts')
