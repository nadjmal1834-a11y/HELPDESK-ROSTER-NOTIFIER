"""Build the single-file web page and the Android asset from template.html.

Needs web/roster.json (private, git-ignored) and web/logo.png.
Run from the repo root:  python3 web/build.py
"""
import base64, json, os, pathlib
here = pathlib.Path(__file__).parent
root = here.parent
tpl = (here / 'template.html').read_text()
data = json.loads((here / 'roster.json').read_text()); data['rev'] = os.environ.get('ROSTER_REV', 'orig')  # change it to make phones drop their saved copy
data = json.dumps(data, separators=(',', ':')).replace('<', '\\u003c')
logo = 'data:image/png;base64,' + base64.b64encode((here / 'logo.png').read_bytes()).decode()
page = tpl.replace('__DATA__', data).replace('__LOGO__', logo)
(root / 'index.html').write_text(page)
# the app bundles the spreadsheet reader locally instead of loading it from a CDN
cdn = 'https://cdnjs.cloudflare.com/ajax/libs/xlsx/0.18.5/xlsx.full.min.js'
(root / 'android/app/src/main/assets/index.html').write_text(page.replace(cdn, 'xlsx.full.min.js'))
