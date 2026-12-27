"""Comprobaciones locales sin SDK; no sustit­uyen la instrumentación de Room."""
import sqlite3
import re
from pathlib import Path
from xml.etree import ElementTree

main = Path('app/src/main')
source = main / 'java/com/samuelpart/stickeraudi'
manifest = ElementTree.parse(main / 'AndroidManifest.xml')
a = '{http://schemas.android.com/apk/res/android}'
p = next(x for x in manifest.iter('provider') if x.get(a+'name') == '.provider.StickerContentProvider')
assert p.get(a+'enabled') == 'true' and p.get(a+'readPermission') == 'com.whatsapp.sticker.READ'
room = (source / 'data/local/database/StickerDatabase.kt').read_text()
db = sqlite3.connect(':memory:')
db.executescript('''
PRAGMA foreign_keys=ON;
CREATE TABLE packs(id TEXT PRIMARY KEY, version INTEGER NOT NULL);
CREATE TABLE stickers(packId TEXT REFERENCES packs(id) ON DELETE CASCADE, position INTEGER,
    file TEXT, emojis TEXT, PRIMARY KEY(packId,position));
INSERT INTO packs VALUES('abc',1);
INSERT INTO stickers VALUES('abc',0,'a.webp','🙂');
''')
db.execute(re.search(r'db.execSQL\("([^"]+)"', room)[1])
assert db.execute('SELECT description, file FROM stickers').fetchone() == ('','a.webp')
remove = re.search(r'@Query\("(DELETE [^"]+)"', room)[1]
assert db.execute(remove, ('abc',2)).rowcount == 0
assert db.execute(remove, ('abc',1)).rowcount == 1
assert not db.execute('SELECT * FROM stickers').fetchall()
db.rollback()
assert db.execute('SELECT count(*) FROM stickers').fetchone()[0] == 1
print('OK: manifest, migración, versión obsoleta, cascada y rollback')
