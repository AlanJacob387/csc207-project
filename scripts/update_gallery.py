#!/usr/bin/env python3
"""Replace the README gallery only after genuine final-app screenshots exist."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
GALLERY = [
    ('Sign in', 'login'), ('Create an account', 'signup'), ('Database connection', 'database'),
    ('Calendar', 'calendar'), ('Events', 'events'), ('New Event', 'new-event'),
    ('Event details and weather', 'weather'), ('Attendance', 'attendance'),
    ('Player RSVP', 'rsvp-player'), ('Coach RSVP', 'rsvp-coach'), ('My Stats', 'my-stats'),
    ('Roster', 'roster'), ('Manage Users', 'admin'), ('Parent links', 'parent-links'),
    ('Account', 'account'), ('Announcements', 'announcements'), ('Notifications', 'notifications'),
    ('Parent absence notices', 'absence-notices'), ('Weather address lookup', 'weather-lookup'),
]


def main():
    missing = []
    for _, name in GALLERY:
        path = ROOT / f'docs/images/{name}.png'
        if not path.is_file() or path.read_bytes()[:8] != b'\x89PNG\r\n\x1a\n':
            missing.append(path.name)
    if missing:
        raise SystemExit('Capture genuine PNG screenshots first: ' + ', '.join(missing))
    readme = ROOT / 'README.md'
    content = readme.read_text(encoding='utf-8')
    if content.count('\n## Screenshots\n') != 1:
        raise SystemExit('Expected exactly one screenshots section.')
    prefix, old = content.split('\n## Screenshots\n', 1)
    if '\n## ' in old:
        raise SystemExit('Screenshots is no longer the final section. Review manually.')
    gallery = ['## Screenshots', '', 'Current TEAM interface using fictional demonstration data.', '']
    for title, name in GALLERY:
        gallery += [f'### {title}', '', f'![{title}](docs/images/{name}.png)', '']
    readme.write_text(prefix + '\n' + '\n'.join(gallery) + '\n', encoding='utf-8')
    print('Updated README gallery. Visually inspect every image before staging.')


if __name__ == '__main__':
    main()
