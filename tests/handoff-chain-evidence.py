#!/usr/bin/env python3
"""Verify native per-hop journal assertions and one terminal chain receipt."""
import argparse
import re
from pathlib import Path

LOG = re.compile(r'^\s*\d\d-\d\d\s+\d\d:\d\d:\d\d\.\d+\s+\d+\s+\d+\s+I\s+LoopChatQA:\s+(.*)$')
STEP = re.compile(r'OWNED_HANDOFF_STEP ([1-9]\d*)/([1-9]\d*) (/c/qa-long-[a-f0-9-]{36}-)([1-9]\d*)')
SUMMARY = re.compile(r'^\s*OK \((\d+) tests?\)\s*$', re.M)
FAILURE = re.compile(r'FAILURES!!!|INSTRUMENTATION_FAILED|Process crashed|INSTRUMENTATION_ABORTED')


def verify(instrumentation, logcat, count):
    if count not in (5, 100):
        raise ValueError('unsupported chain length')
    if FAILURE.search(instrumentation) or SUMMARY.findall(instrumentation) != ['1']:
        raise ValueError('expected one passing Android test')
    final = 'OWNED_HANDOFF_PILOT_PASS' if count == 5 else 'OWNED_HANDOFF_HUNDRED_PASS'
    events = [m[1] for line in logcat.splitlines() if (m := LOG.fullmatch(line)) and m[1].startswith('OWNED_HANDOFF_')]
    if len(events) != count + 1 or events[-1] != final:
        raise ValueError('unexpected number/order of native chain receipts')
    prefix = None
    for i, event in enumerate(events[:-1], 1):
        m = STEP.fullmatch(event)
        if not m or (int(m[1]), int(m[2]), int(m[4])) != (i, count, i):
            raise ValueError(f'wrong handoff step {i}')
        if prefix is not None and m[3] != prefix:
            raise ValueError('different chain identity')
        prefix = m[3]
    return count


def self_test():
    p = '12-08 19:00:00.001  100  200 I LoopChatQA: '
    prefix = '/c/qa-long-12345678-1234-1234-1234-123456789abc-'
    def chain(n):
        return '\n'.join([p + f'OWNED_HANDOFF_STEP {i}/{n} {prefix}{i}' for i in range(1, n+1)] + [p + ('OWNED_HANDOFF_PILOT_PASS' if n == 5 else 'OWNED_HANDOFF_HUNDRED_PASS')])
    t = 'OK (1 test)\n'
    log = chain(5)
    assert verify(t, log, 5) == 5
    assert verify(t, chain(100), 100) == 100
    cases = [(t, log, 100), (t, log, 3), ('OK (2 tests)', log, 5), (t+t, log, 5), (t+'FAILURES!!!', log, 5), (t, '\n'.join(log.splitlines()[1:]), 5), (t, log+'\n'+log.splitlines()[0], 5), (t, log.replace('3/5', '2/5'), 5), (t, log.replace(prefix+'3', prefix+'2'), 5), (t, log.replace(prefix+'3', prefix.replace('12345678','87654321',1)+'3'), 5), (t, log.replace('I LoopChatQA:', 'I OtherTag:'), 5), (t, log.replace('OWNED_HANDOFF_PILOT_PASS', 'OWNED_HANDOFF_HUNDRED_PASS'), 5), (t, log.replace('OWNED_HANDOFF_PILOT_PASS', 'OWNED_HANDOFF_PILOT_PASS_SUFFIX'), 5), (t, '\n'.join([log.splitlines()[-1]]+log.splitlines()[:-1]), 5)]
    for i, args in enumerate(cases, 1):
        try:
            verify(*args)
        except ValueError:
            continue
        raise AssertionError(f'negative case {i} accepted')
    print(f'PASS: 2 positive and {len(cases)} negative synthetic chain evidence cases')


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--self-test', action='store_true')
    parser.add_argument('--instrumentation', type=Path)
    parser.add_argument('--logcat', type=Path)
    parser.add_argument('--count', type=int)
    args = parser.parse_args()
    if args.self_test:
        self_test()
    else:
        if not (args.instrumentation and args.logcat and args.count):
            parser.error('instrumentation, logcat and count required')
        print(f'PASS: {verify(args.instrumentation.read_text(), args.logcat.read_text(), args.count)} ordered native handoff receipts')
