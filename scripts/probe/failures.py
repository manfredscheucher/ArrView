"""Prints the failed tests of the last Gradle jvmTest run (name and message)."""
import glob, sys, xml.etree.ElementTree as ET
for f in glob.glob('composeApp/build/test-results/jvmTest/*.xml'):
    r = ET.parse(f).getroot()
    print(r.get('name').split('.')[-1], r.get('tests'), 'fail', r.get('failures'), 'err', r.get('errors'))
    for tc in r.iter('testcase'):
        for fl in tc.findall('failure') + tc.findall('error'):
            print('  ', tc.get('name'), '::', (fl.text or '')[:int(sys.argv[1]) if len(sys.argv) > 1 else 600])
