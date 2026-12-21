"""Write a made-up roster (no real names or numbers) for test builds, starting today.

Usage: python3 web/make_sample.py > web/roster.json
"""
import datetime as dt, json

staff = [{'n': n, 'full': f'{n} Sample', 'tel': '', 'code': c} for n, c in
         [('Alex', 'A'), ('Bea', 'B'), ('Cal', 'C'), ('Dee', 'D')]]
shifts = [('07:30', '15:00'), ('10:30', '18:00'), ('12:00', '19:30'), ('13:00', '20:30')]
today = dt.date.today()
days = {}
for i in range(-2, 14):
    d = today + dt.timedelta(days=i)
    day = {}
    for k, s in enumerate(staff):
        if (i + k) % 5 == 4:
            day[s['n']] = {'t': 'off'}
        else:
            a, b = shifts[(i + k) % len(shifts)]
            day[s['n']] = {'t': 'shift', 's': a, 'e': b}
    days[d.isoformat()] = {'staff': day, 'standby': {'who': staff[i % len(staff)]['n'], 's': '20:30', 'e': '23:30'}}
print(json.dumps({'staff': staff, 'days': days}, separators=(',', ':')))
