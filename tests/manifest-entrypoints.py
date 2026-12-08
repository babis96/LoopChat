import argparse
import copy
import xml.etree.ElementTree as ET

A = '{http://schemas.android.com/apk/res/android}'
NATIVE = {'.NativeWorkspaceActivity', '.NativeMarkerShare'}


def routes(root):
    app = root.find('application')
    assert app is not None, 'application missing'
    assert not app.findall('activity-alias'), 'unexpected activity alias'
    entries = app.findall('activity')
    activities = {a.get(A+'name'): a for a in entries}
    assert len(entries) == len(activities), 'duplicate activity name'
    launchers, shares = set(), set()
    for name, activity in activities.items():
        for f in activity.findall('intent-filter'):
            actions = {a.get(A+'name') for a in f.findall('action')}
            categories = {c.get(A+'name') for c in f.findall('category')}
            if 'android.intent.action.MAIN' in actions and 'android.intent.category.LAUNCHER' in categories:
                launchers.add(name)
            if actions & {'android.intent.action.SEND', 'android.intent.action.PROCESS_TEXT'}:
                shares.add(name)
    return app, activities, launchers, shares


def validate(root, retired):
    app, activities, launchers, shares = routes(root)
    expected = {'.MainActivity'} if retired else {'.MainActivity'} | NATIVE
    assert set(activities) == expected, 'unexpected registered activity'
    assert launchers == ({'.MainActivity'} if retired else {'.MainActivity', '.NativeWorkspaceActivity'}), launchers
    assert shares == (set() if retired else {'.NativeMarkerShare'}), shares
    assert activities['.MainActivity'].get(A+'exported') == 'true'
    assert activities['.MainActivity'].get(A+'launchMode') == 'singleTop'
    services = app.findall('service')
    assert len(services) == 1 and services[0].get(A+'name') == '.LoopService', 'service changed'
    service = services[0]
    assert service.get(A+'exported') == 'false'
    assert service.get(A+'foregroundServiceType') == 'specialUse'
    receivers = app.findall('receiver')
    assert len(receivers) == 1 and receivers[0].get(A+'name') == '.TermuxResultReceiver', 'receiver changed'
    receiver = receivers[0]
    assert receiver.get(A+'exported') == 'false'
    assert not app.findall('provider'), 'unexpected provider'
    assert app.get(A+'allowBackup') == 'false'
    assert app.get(A+'usesCleartextTraffic') == 'false'


def simulate(root):
    candidate = copy.deepcopy(root)
    app, activities, _, _ = routes(candidate)
    for name in NATIVE:
        app.remove(activities[name])
    validate(candidate, True)
    assert ET.tostring(candidate.find('application').find('service')) == ET.tostring(root.find('application').find('service'))
    assert ET.tostring(candidate.find('application').find('receiver')) == ET.tostring(root.find('application').find('receiver'))
    return candidate


def negative_controls(retired_root):
    def app(root):
        return root.find('application')

    def reject(change):
        bad = copy.deepcopy(retired_root)
        change(app(bad))
        try:
            validate(bad, True)
        except AssertionError:
            return
        raise AssertionError('unsafe retirement mutation accepted')

    changes = [
        lambda a: ET.SubElement(a, 'activity-alias', {A+'name': '.Alias', A+'targetActivity': '.MainActivity', A+'exported': 'true'}),
        lambda a: ET.SubElement(a, 'activity', {A+'name': '.Unexpected', A+'exported': 'true'}),
        lambda a: a.append(copy.deepcopy(a.find('activity'))),
        lambda a: a.remove(a.find('receiver')),
        lambda a: a.find('receiver').set(A+'exported', 'true'),
        lambda a: a.find('service').set(A+'exported', 'true'),
        lambda a: a.find('activity').set(A+'exported', 'false'),
        lambda a: ET.SubElement(a, 'provider', {A+'name': '.UnexpectedProvider'}),
        lambda a: a.set(A+'allowBackup', 'true'),
        lambda a: a.set(A+'usesCleartextTraffic', 'true'),
    ]
    for change in changes:
        reject(change)
    print('PASS: %d negative retirement controls' % len(changes))


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('manifest')
    parser.add_argument('--retired', action='store_true')
    args = parser.parse_args()
    root = ET.parse(args.manifest).getroot()
    validate(root, args.retired)
    candidate = root if args.retired else simulate(root)
    negative_controls(candidate)
    print('PASS: manifest entry-point contract; ' + ('retired' if args.retired else 'current and in-memory retirement simulation'))
