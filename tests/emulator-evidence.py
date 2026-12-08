import argparse
import re
from pathlib import Path


MARKER = re.compile(r'^\s*\d\d-\d\d\s+\d\d:\d\d:\d\d\.\d+\s+\d+\s+\d+\s+I\s+LoopChatQA:\s+([A-Z_]+_PASS)(?:\s|$)')
SUMMARY = re.compile(r'^\s*OK \((\d+) tests?\)\s*$', re.M)
FAILURE = re.compile(r'FAILURES!!!|INSTRUMENTATION_FAILED|Process crashed|INSTRUMENTATION_ABORTED')


def verify(workflow, instrumentation, logcat, expected):
    required = re.findall(r"grep -Fq '([A-Z_]+_PASS)' rc7-logcat\.txt", workflow)
    if not required or len(set(required)) != len(required):
        raise ValueError('missing or duplicate required marker definitions')
    actual = {m.group(1) for line in logcat.splitlines() if (m := MARKER.match(line))}
    if set(required) - actual:
        raise ValueError('missing actual logcat markers: ' + ', '.join(sorted(set(required) - actual)))
    if FAILURE.search(instrumentation) or SUMMARY.findall(instrumentation) != [str(expected)]:
        raise ValueError('instrumentation summary does not match expected passing test count')
    return len(required)


def self_test():
    workflow = "grep -Fq 'FIRST_PASS' rc7-logcat.txt\ngrep -Fq 'SECOND_PASS' rc7-logcat.txt"
    line = '12-08 18:00:00.001  100  200 I LoopChatQA: '
    log = line + 'FIRST_PASS detail\n' + line + 'SECOND_PASS\n'
    assert verify(workflow, 'OK (74 tests)\n', log, 74) == 2
    cases = [
        (workflow, 'OK (73 tests)', log),
        (workflow, 'OK (74 tests)\nFAILURES!!!', log),
        (workflow, 'OK (74 tests)\nINSTRUMENTATION_ABORTED', log),
        (workflow, 'OK (74 tests)\nOK (74 tests)', log),
        (workflow, '', log),
        (workflow, 'OK (74 tests)', log.replace('I LoopChatQA:', 'I OtherTag:')),
        (workflow, 'OK (74 tests)', log.replace('SECOND_PASS', 'SECOND_PASS_SUFFIX')),
        (workflow, 'OK (74 tests)', "grep -Fq 'FIRST_PASS'\ngrep -Fq 'SECOND_PASS'"),
        (workflow, 'OK (74 tests)', log.splitlines()[0]),
        (workflow + '\n' + workflow, 'OK (74 tests)', log),
        ('', 'OK (74 tests)', log),
    ]
    for case in cases:
        try:
            verify(*case, 74)
        except ValueError:
            continue
        raise AssertionError('invalid evidence accepted: ' + repr(case))
    print('PASS: 1 valid and 11 invalid synthetic evidence cases')


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--self-test', action='store_true')
    parser.add_argument('--workflow', type=Path)
    parser.add_argument('--instrumentation', type=Path)
    parser.add_argument('--logcat', type=Path)
    parser.add_argument('--expected', type=int)
    args = parser.parse_args()
    if args.self_test:
        self_test()
    else:
        if not all((args.workflow, args.instrumentation, args.logcat, args.expected)) or args.expected < 1:
            parser.error('all four evidence arguments are required')
        count = verify(args.workflow.read_text(), args.instrumentation.read_text(), args.logcat.read_text(), args.expected)
        print(f'PASS: {args.expected} Android tests and {count} actual logcat markers')
