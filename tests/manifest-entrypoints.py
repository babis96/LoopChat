import argparse
import copy
import xml.etree.ElementTree as ET

A = '{http://schemas.android.com/apk/res/android}'
NATIVE = {'.NativeWorkspaceActivity', '.NativeMarkerShare'}


def routes(root):
    app = root.find('application')
    assert app is not None, 'application missing'
    activities = {a.get(A+'name'): a for a in app.findall('activity')}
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
    assert launchers == ({'.MainActivity'} if retired else {'.MainActivity', '.NativeWorkspaceActivity'}), launchers
    assert shares == (set() if retired else {'.NativeMarkerShare'}), shares
    assert activities['.MainActivity'].get(A+'exported') == 'true'
    assert activities['.MainActivity'].get(A+'launchMode') == 'singleTop'
    if retired:
        assert not NATIVE.intersection(activities), 'native activities still registered'
    service = next(s for s in app.findall('service') if s.get(A+'name') == '.LoopService')
    assert service.get(A+'exported') == 'false'
    assert service.get(A+'foregroundServiceType') == 'specialUse'
    receiver = next(r for r in app.findall('receiver') if r.get(A+'name') == '.TermuxResultReceiver')
    assert receiver.get(A+'exported') == 'false'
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


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('manifest')
    parser.add_argument('--retired', action='store_true')
    args = parser.parse_args()
    root = ET.parse(args.manifest).getroot()
    validate(root, args.retired)
    if not args.retired:
        simulate(root)
    print('PASS: manifest entry-point contract; ' + ('retired' if args.retired else 'current and in-memory retirement simulation'))
