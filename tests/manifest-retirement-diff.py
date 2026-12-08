import argparse
import copy
import xml.etree.ElementTree as ET

A = '{http://schemas.android.com/apk/res/android}'
NATIVE = {'.NativeWorkspaceActivity', '.NativeMarkerShare'}


def shape(node):
    return (node.tag, tuple(sorted(node.attrib.items())),
            (node.text or '').strip(), (node.tail or '').strip(),
            tuple(shape(child) for child in node))


def expected_retirement(baseline):
    candidate = copy.deepcopy(baseline)
    app = candidate.find('application')
    assert app is not None, 'application missing'
    removed = set()
    for activity in list(app.findall('activity')):
        name = activity.get(A + 'name')
        if name in NATIVE:
            assert name not in removed, 'duplicate retired activity'
            removed.add(name)
            app.remove(activity)
    assert removed == NATIVE, 'baseline must contain both Native activities'
    return candidate


def validate(baseline, candidate):
    assert shape(expected_retirement(baseline)) == shape(candidate), 'changes beyond Native registration removal'


def self_test(baseline):
    candidate = expected_retirement(baseline)
    validate(baseline, candidate)
    changes = [
        lambda r: r.remove(r.find('uses-permission')),
        lambda r: r.remove(r.find('queries')),
        lambda r: r.find('application').remove(r.find('application/receiver')),
        lambda r: r.find('application/service').set(A+'foregroundServiceType', 'dataSync'),
        lambda r: r.find('application/activity').set(A+'launchMode', 'standard'),
        lambda r: r.find('application').set(A+'allowBackup', 'true'),
        lambda r: ET.SubElement(r.find('application'), 'activity', {A+'name': '.Unexpected'}),
        lambda r: r.find('application/receiver').set(A+'exported', 'true'),
        lambda r: r.find('application/service/property').set(A+'value', 'changed'),
        lambda r: r.find('application/activity/intent-filter').remove(r.find('application/activity/intent-filter/category')),
    ]
    for change in changes:
        bad = copy.deepcopy(candidate)
        change(bad)
        try:
            validate(baseline, bad)
        except AssertionError:
            continue
        raise AssertionError('unapproved change accepted')
    print('PASS: 1 exact retirement simulation and 10 negative controls')


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('baseline')
    parser.add_argument('candidate', nargs='?')
    args = parser.parse_args()
    baseline = ET.parse(args.baseline).getroot()
    self_test(baseline)
    if args.candidate:
        validate(baseline, ET.parse(args.candidate).getroot())
        print('PASS: candidate differs only by the two Native activities')
