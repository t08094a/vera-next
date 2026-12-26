#!/usr/bin/env python3
"""Erzeugt kuenstliche Testdateien des Altsystems VERA (Feature 024, research R10).

Alle Daten sind erfunden. Verschluesselt wird mit dem Testschluessel TEST_KEY nach dem Verfahren
von vera-decrypt (AES-128, Seiten zu 4096 Byte, OFB-Schluesselstrom je Seite mit der Seitennummer
als IV, Header-Bytes 16-23 der ersten Seite unverschluesselt). Der Schluessel des echten
Altsystems kommt nie in dieses Repository.

Aufruf:  python3 generate.py      (nur Standardbibliothek; AES ist unten in reinem Python)
"""
import io
import os
import sqlite3
import struct
import tempfile
import zipfile
from pathlib import Path

TEST_KEY = b"Testschluessel01"
WRONG_KEY = b"FalscherSchluess"
PAGE = 4096
HERE = Path(__file__).resolve().parent

SCHEMA = [
    'CREATE TABLE "article_template" ("articleID" TEXT, "ascorder" TEXT, "name" TEXT, "attrib1" TEXT,'
    ' "attrib2" TEXT, "attrib3" TEXT, "attrib4" TEXT, "attrib5" TEXT, "attrib6" TEXT, "attrib7" TEXT,'
    ' "attrib8" TEXT)',
    'CREATE TABLE "client" ("anrede" TEXT, "firma" TEXT, "vorname" TEXT, "nachname" TEXT,'
    ' "strasse" TEXT, "plz" TEXT, "ort" TEXT, "telefon" TEXT, "mobil" TEXT, "email" TEXT,'
    ' "fax" TEXT, "bank" TEXT, "iban" TEXT, "mandatnr" TEXT, "vertrauensperson" TEXT,'
    ' "mitgliedseit" TEXT, "ortsverein" TEXT, "notizen" TEXT, "netto" BOOLEAN)',
    "CREATE TABLE 'data' ('idauto' INTEGER PRIMARY KEY AUTOINCREMENT, 'articleID' INTEGER,"
    " 'value' INTEGER, 'attribut1' TEXT, 'attribut2' TEXT, 'attribut3' TEXT, 'attribut4' TEXT,"
    " 'attribut5' TEXT, 'attribut6' TEXT, 'attribut7' TEXT, 'attribut8' TEXT, 'zuviel' TEXT)",
    'CREATE TABLE "sums" ("sumErntewert" TEXT, "sumVorraeteAlteErnte" TEXT, "sumAufraeumErnte" TEXT,'
    ' "sumTotesInventar" TEXT, "sumMaehdrescher" TEXT, "sumSchlepper40000" TEXT,'
    ' "sumTotesInventarGewerbe" TEXT, "sumTotesInventarEinzelstuecke" TEXT,'
    ' "sumLebendesInventar" TEXT, "sumHaeuslichesInventar" TEXT, "sumVorsorgeBis15Prozent" TEXT,'
    ' "sumFeuerwehrkosten" TEXT, "sumAufraeumRettungskosten" TEXT, "sumVersicherungssummeAlt" TEXT,'
    ' "sumHash" TEXT, "sumPos" TEXT)',
    'CREATE TABLE "print" ("Antragstyp" TEXT, "Datum" TEXT, "GueltigAb" TEXT, "KatEins" TEXT,'
    ' "KatZweiA" TEXT, "KatZweiB" TEXT, "KatZweiC" TEXT, "KatDrei" TEXT, "KatVier" TEXT,'
    ' "KatFuenf" TEXT, "KatFuenfProzent" TEXT, "KatSechs" TEXT, "KatSieben" TEXT,'
    ' "KatSiebenProzent" TEXT, "Gesamt" TEXT, "Bisher" TEXT, "Aufnahme" TEXT, "Erhoehung" TEXT,'
    ' "VorraeteErnte" TEXT, "Aufraeumungsarbeiten" TEXT, "Maehdrescher" TEXT,'
    ' "Schlepper40000" TEXT, "Hash" TEXT, "Pos" TEXT)',
]

# --- AES-128, nur Verschluesselung eines Blocks (FIPS 197), reines Python -----------------------
_SBOX = bytes.fromhex(
    "637c777bf26b6fc53001672bfed7ab76ca82c97dfa5947f0add4a2af9ca472c0"
    "b7fd9326363ff7cc34a5e5f171d8311504c723c31896059a071280e2eb27b275"
    "09832c1a1b6e5aa0523bd6b329e32f8453d100ed20fcb15b6acbbe394a4c58cf"
    "d0efaafb434d338545f9027f503c9fa851a3408f929d38f5bcb6da2110fff3d2"
    "cd0c13ec5f974417c4a77e3d645d197360814fdc222a908846eeb814de5e0bdb"
    "e0323a0a4906245cc2d3ac629195e479e7c8376d8dd54ea96c56f4ea657aae08"
    "ba78252e1ca6b4c6e8dd741f4bbd8b8a703eb5664803f60e613557b986c11d9e"
    "e1f8981169d98e949b1e87e9ce5528df8ca1890dbfe6426841992d0fb054bb16")


def _xtime(a):
    return ((a << 1) ^ 0x1B) & 0xFF if a & 0x80 else a << 1


def _expand(key):
    words = [list(key[i:i + 4]) for i in range(0, 16, 4)]
    rcon = 1
    for i in range(4, 44):
        t = list(words[i - 1])
        if i % 4 == 0:
            t = [_SBOX[b] for b in t[1:] + t[:1]]
            t[0] ^= rcon
            rcon = _xtime(rcon)
        words.append([a ^ b for a, b in zip(words[i - 4], t)])
    return [sum(words[r * 4:r * 4 + 4], []) for r in range(11)]


class Aes128:
    """Encrypts single 16-byte blocks; enough for the OFB key stream of the old system."""

    def __init__(self, key):
        self._round_keys = _expand(key)

    def encrypt(self, block):
        s = [a ^ b for a, b in zip(block, self._round_keys[0])]
        for rnd in range(1, 11):
            s = [_SBOX[b] for b in s]
            s = [s[(i + 4 * (i % 4)) % 16] for i in range(16)]
            if rnd != 10:
                mixed = []
                for c in range(4):
                    a = s[4 * c:4 * c + 4]
                    t = a[0] ^ a[1] ^ a[2] ^ a[3]
                    mixed += [a[i] ^ t ^ _xtime(a[i] ^ a[(i + 1) % 4]) for i in range(4)]
                s = mixed
            s = [a ^ b for a, b in zip(s, self._round_keys[rnd])]
        return bytes(s)



def euro(value):
    """Formats whole euros like the old system: thousands with a dot."""
    return f"{value:,}".replace(",", ".")


def client(number, name="Hof Testmann", notes="Hofhund freundlich", iban="DE12500105170648489890",
           street="Testweg 7", plz="91999", email="max@example.org"):
    return {
        "anrede": "Herr", "firma": "", "vorname": "Max", "nachname": name, "strasse": street,
        "plz": plz, "ort": "Testdorf", "telefon": "09123 4567", "mobil": "0171 1234567",
        "email": email, "fax": "09123 4568", "bank": "Testbank", "iban": iban,
        "mandatnr": number, "vertrauensperson": "Erika Vertrauen", "mitgliedseit": "1998",
        "ortsverein": "09123 9999", "notizen": notes, "netto": None,
    }


# (articleID, value, {attribute number: text}) of a typical farm. The attribute numbers follow the
# catalog of the old system: for a Schlepper attribute 2 is the registration plate, 3 the make and
# 4 the year of manufacture (backend/src/main/resources/mandate/legacy-articles.csv).
FARM = [
    ("1010001000010", 112000, {1: "70", 2: "80", 3: "20"}),  # Getreide: 70 ha x 80 dt/ha x 20 EUR/dt
    ("1010001000020", 0, {1: "0", 2: "0", 3: "0"}),          # leere Formularzeile
    ("1010001000070", 33600, {}),                              # Aufraeumarbeiten
    ("2121002100010", 25000, {2: "Lemken", 3: "4-Schar"}),     # Anbaupflug: Fabrikat, Beschreibung
    ("2121002100999", 1000, {1: "Steinsammler", 2: "Kongskilde"}),  # Sonstiges mit Bezeichnung
    ("2121152115010", 12000, {2: "AB-CD 123", 3: "Fendt", 4: "1998", 8: "mit Frontlader"}),
    ("2121152115170", 4000, {}),                               # Dungkarren ohne Angaben
    ("2121302130000#1", 0, {1: "Kuhstall alt"}),               # Kopfzeile Rinderstall 1
    ("2121302130010#1", 8000, {2: "12"}),                      # Viehstaende, Anzahl 12
    ("2121302130010#2", 3000, {2: "4"}),                       # Rinderstall 2
    ("2121402140020", 1500, {2: "Spritzmittel", 3: "200"}),    # Pflanzenschutzmittel
    ("2121999999999", 2500, {}),                               # unbekannter Artikel der Summe 2
    ("2323002300999", 60000, {1: "Oldtimer-Schlepper", 2: "Lanz Bulldog", 5: "85000"}),
    ("3030003000030", 900, {2: "3"}),                          # Milchkuehe, Anzahl 3
    ("4140004100000", 0, {1: "Stube"}),                        # Kopfzeile Wohnzimmer
    ("4140004100010", 700, {2: "Sofa und Schrank"}),           # Wohnzimmer
    ("4140554155010#", 1200, {2: "Daunen"}),                   # Sonstiges: leere Instanz wie im Altsystem
    ("", 117800, {}),                                          # Zeile ohne Artikel-ID, ignoriert
]
FARM_SUMS = {1: 145600, 2: 117000, 3: 900, 4: 1900}


def sums_row(sums, vorsorge=15000, feuerwehr=5000, aufraeum=10000):
    return {
        "sumErntewert": euro(sums[1]), "sumVorraeteAlteErnte": "0", "sumAufraeumErnte": "33600",
        "sumTotesInventar": euro(sums[2]), "sumMaehdrescher": "0", "sumSchlepper40000": "0",
        "sumTotesInventarGewerbe": "0", "sumTotesInventarEinzelstuecke": "60.000",
        "sumLebendesInventar": euro(sums[3]), "sumHaeuslichesInventar": euro(sums[4]),
        "sumVorsorgeBis15Prozent": str(vorsorge), "sumFeuerwehrkosten": euro(feuerwehr),
        "sumAufraeumRettungskosten": euro(aufraeum), "sumVersicherungssummeAlt": None,
        "sumHash": "", "sumPos": "",
    }


def total(sums, vorsorge=15000, feuerwehr=5000, aufraeum=10000):
    return sum(sums.values()) + vorsorge + feuerwehr + aufraeum


def print_row(datum, gueltig, gesamt, art="Neuaufnahme"):
    row = {k: "" for k in ("KatEins", "KatZweiA", "KatZweiB", "KatZweiC", "KatDrei", "KatVier",
                           "KatFuenf", "KatFuenfProzent", "KatSechs", "KatSieben",
                           "KatSiebenProzent", "Aufnahme", "Erhoehung", "VorraeteErnte",
                           "Aufraeumungsarbeiten", "Maehdrescher", "Schlepper40000", "Hash",
                           "Pos")}
    row.update({"Antragstyp": art, "Datum": datum, "GueltigAb": gueltig, "Gesamt": euro(gesamt),
                "Bisher": "0"})
    return row


def database(client_row, rows, sums, prints, extra_clients=(), templates=()):
    """Builds the plain SQLite file in a temporary directory and returns its bytes."""
    with tempfile.TemporaryDirectory() as tmp:
        path = os.path.join(tmp, "db.sqlite")
        con = sqlite3.connect(path)
        con.execute("PRAGMA page_size=4096")
        for statement in SCHEMA:
            con.execute(statement)
        con.execute(
            "INSERT INTO article_template VALUES ('1010001000010','20','Getreide','','','','','','','','')")
        for article, name in templates:
            con.execute(
                "INSERT INTO article_template (articleID, ascorder, name) VALUES (?, '1', ?)",
                (article, name))
        for c in (client_row, *extra_clients):
            con.execute(f"INSERT INTO client ({','.join(c)}) VALUES ({','.join('?' * len(c))})",
                        list(c.values()))
        for article, value, attributes in rows:
            article_value = int(article) if article.isdigit() else article
            texts = [attributes.get(i, "") for i in range(1, 9)]
            con.execute(
                "INSERT INTO data (articleID, value, attribut1, attribut2, attribut3, attribut4,"
                " attribut5, attribut6, attribut7, attribut8) VALUES (?,?,?,?,?,?,?,?,?,?)",
                (article_value, value, *texts))
        if sums is not None:
            con.execute(f"INSERT INTO sums ({','.join(sums)}) VALUES ({','.join('?' * len(sums))})",
                        list(sums.values()))
        for p in prints:
            con.execute(f"INSERT INTO print ({','.join(p)}) VALUES ({','.join('?' * len(p))})",
                        list(p.values()))
        con.commit()
        con.execute("VACUUM")
        con.close()
        return Path(path).read_bytes()


def encrypt(plain, key=TEST_KEY):
    """Encrypts like the old system; decryption is the same operation."""
    cipher = Aes128(key)
    out = bytearray()
    for i in range(0, len(plain), PAGE):
        page = plain[i:i + PAGE]
        block = struct.pack("<I", i // PAGE + 1) + bytes(12)
        stream = bytearray()
        while len(stream) < len(page):
            block = cipher.encrypt(block)
            stream += block
        enc = bytearray(a ^ b for a, b in zip(page, stream))
        if i == 0:
            enc[16:24] = page[16:24]
        out += enc
    return bytes(out)


def farm(number, **kwargs):
    gesamt = total(FARM_SUMS)
    return database(client(number, **kwargs), FARM, sums_row(FARM_SUMS),
                    [print_row("2025-01-10 10:00:00", "01.01.2025", 200000),
                     print_row("2026-11-16 19:04:06", "08.07.2026", gesamt, "Erhöhung")])


def small(number, value, name, **kwargs):
    sums = {1: 0, 2: value, 3: 0, 4: 0}
    rows = [("2121002100010", value, {2: "Lemken", 3: "Pflug"})]
    row = sums_row(sums, 0, 0, 0)
    row["sumTotesInventarEinzelstuecke"] = "0"
    row["sumAufraeumErnte"] = "0"
    return database(client(number, name=name, **kwargs), rows, row,
                    [print_row("2026-11-01 10:00:00", "01.11.2026", value)])


# --- Angriffsdateien ------------------------------------------------------------------------------
def root_page(plain, table):
    with tempfile.TemporaryDirectory() as tmp:
        path = os.path.join(tmp, "db.sqlite")
        Path(path).write_bytes(plain)
        con = sqlite3.connect(path)
        (page,) = con.execute("SELECT rootpage FROM sqlite_master WHERE name = ?", (table,)).fetchone()
        con.close()
        return page


def interior(right_child):
    """An interior table page without cells whose right child is the given page."""
    page = bytearray(PAGE)
    page[0] = 0x05
    struct.pack_into(">HHHBI", page, 1, 0, 0, 0, 0, right_child)
    page[5:7] = struct.pack(">H", PAGE)
    return page


def sqlite_cycle(plain):
    """The root of table data points to itself."""
    data = bytearray(plain)
    root = root_page(plain, "data")
    data[(root - 1) * PAGE:root * PAGE] = interior(root)
    return bytes(data)


def sqlite_deep(plain, depth=40):
    """The root of table data starts a chain of interior pages deeper than any real file."""
    data = bytearray(plain)
    root = root_page(plain, "data")
    pages = len(data) // PAGE
    original = bytes(data[(root - 1) * PAGE:root * PAGE])
    chain = list(range(pages + 1, pages + depth + 1))
    data[(root - 1) * PAGE:root * PAGE] = interior(chain[0])
    for index, number in enumerate(chain):
        data += interior(chain[index + 1]) if index + 1 < len(chain) else original
    struct.pack_into(">I", data, 28, len(data) // PAGE)
    return bytes(data)


def sqlite_length(plain):
    """The only row of table client claims a payload that runs past the end of its page."""
    data = bytearray(plain)
    root = root_page(plain, "client")
    base = (root - 1) * PAGE
    assert data[base] == 0x0D, "client must be a single leaf page"
    (cell,) = struct.unpack_from(">H", data, base + 8)
    assert data[base + cell] & 0x80 and not data[base + cell + 1] & 0x80, "two-byte payload size"
    data[base + cell:base + cell + 2] = bytes([0x80 | (4000 >> 7), 4000 & 0x7F])
    return bytes(data)


def zip_with(entries, method=zipfile.ZIP_DEFLATED):
    out = io.BytesIO()
    with zipfile.ZipFile(out, "w", method) as z:
        for name, content in entries:
            z.writestr(zipfile.ZipInfo(name, (2026, 12, 23, 0, 0, 0)), content,
                       compress_type=method, compresslevel=9 if method == zipfile.ZIP_DEFLATED else None)
    return out.getvalue()


def zip_bomb():
    """One entry of 300 MB zeros whose headers claim 4096 bytes: only counting while reading helps."""
    data = bytearray(zip_with([("bombe.vera", bytes(300 * 1024 * 1024))]))
    local = data.find(b"PK\x03\x04")
    central = data.find(b"PK\x01\x02")
    struct.pack_into("<I", data, local + 22, 4096)
    struct.pack_into("<I", data, central + 24, 4096)
    return bytes(data)


# Variants for the branches of the mapping: amount-only harvest value, VAT rounding, invalid plate,
# single items with purchase data, units, a too long stable name, a name from the catalog of the
# file, a row with a decimal value and ignored rows (only invented data).
VARIANTS = [
    ("1010001000010", 1000, {}),                                     # Getreide ohne Angaben
    ("1010001000040", 3030, {1: "101", 3: "30"}),                    # Silomais, netto gerundet
    ("1010001000031", 600, {2: "20", 3: "30"}),                      # Futter 2
    ("1010001000999", 500, {1: "Heu im Lager"}),                     # Sonstiges der Summe 1
    ("2121152115210", 8000, {2: "§§ ungültig", 3: "Golf"}),          # PKW mit ungültigem Kennzeichen
    ("2121002100010", 70000, {2: "Lemken", 3: "Großgerät"}),          # Maschine über 50.000 EUR
    ("2121102110010", 5000, {2: "Claas", 3: "Lexion", 4: "SN-1"}),   # Mähdrescher
    ("2121352135000#1", 0, {1: "S" * 150}),                          # zu langer Name eines Stalls
    ("2121352135010#1", 400, {2: "5"}),                              # Mastbuchten
    ("2323002300999", 55000, {1: "Traktor alt", 2: "Typ X", 3: "AB-C 1", 4: "15.03.2010",
                              5: "60000", 6: "01.01.2011"}),          # Einzelstück mit Kaufdaten
    ("2121402140010", 300, {2: "5,5"}),                              # Düngemittel in Tonnen
    ("4140604160010", 200, {2: "Ölofen"}),                            # Nicht Hauseigentümer
    ("2121999999998", 150, {}),                                      # Name aus dem Katalog der Datei
    ("2121152115170", 0, {2: "nur Text"}),                           # Zeile ohne Betrag
    ("3030003000030", 250.0, {2: "2"}),                              # Betrag als Gleitkommazahl
    ("5050005000010", 999, {}),                                      # Summe 5 steht in sums
]


def variants():
    sums = {1: 5130, 2: 138850, 3: 250, 4: 200}
    row = sums_row(sums, 1000, 500, 1000)
    row["sumTotesInventarEinzelstuecke"] = "55.000"
    person = client("90013", name="Hof Varianten", iban="DE00 0000 0000 0000 0000 00")
    person.update({"firma": "Agrar Test GmbH", "netto": 1, "mitgliedseit": "01.03.1990"})
    return database(person, VARIANTS, row,
                    [print_row("2026-09-01 10:00:00", "01.09.2026", 140000)],
                    templates=[("2121999999998", "Altgerät aus dem Katalog")])


def with_company(number, name, company):
    """A small mandate with company, first and last name (Feature 028)."""
    person = client(number, name=name)
    person["firma"] = company
    return database(person, [("2121002100010", 3000, {2: "Lemken"})],
                    sums_row({1: 0, 2: 3000, 3: 0, 4: 0}, 0, 0, 0),
                    [print_row("2026-10-01 10:00:00", "01.10.2026", 3000)])


def rejected_rows():
    row = sums_row({1: 0, 2: 100, 3: 0, 4: 0}, 0, 0, 0)
    row["sumVorsorgeBis15Prozent"] = "abc"
    rows = [("2121002100010", 100, {2: "Lemken"}), ("9999999999999", 50, {}),
            ("2121002100020", -5, {2: "Lemken"})]
    return database(client("90014", name="Hof Abgelehnt"), rows, row,
                    [print_row("2026-10-01 10:00:00", "01.10.2026", 100)])


def many_rows(count):
    rows = [("3030003000030", 1, {2: "1"}) for _ in range(count)]
    return database(client("90015", name="Hof Viele"), rows,
                    sums_row({1: 0, 2: 0, 3: count, 4: 0}, 0, 0, 0),
                    [print_row("2026-10-01 10:00:00", "01.10.2026", count)])


def write(name, data):
    (HERE / name).write_bytes(data)


def main():
    files = {
        "gueltig-1.vera": encrypt(farm("90001")),
        "gueltig-2.vera": encrypt(small("90002", 10000, "Hof Zweiter")),
        "gueltig-3.vera": encrypt(small("90003", 20000, "Hof Dritter", email="keine Adresse")),
        "ohne-ausdruck.vera": encrypt(database(
            client("90004", name="Hof Ohneausdruck"), [("2121002100010", 5000, {2: "Lemken"})],
            sums_row({1: 0, 2: 5000, 3: 0, 4: 0}, 0, 0, 0), [])),
        "ohne-nummer.vera": encrypt(small("unbekannt", 7000, "Hof Ohnenummer")),
        "abweichung.vera": encrypt(database(
            client("90006", name="Hof Abweichung"), [("2121002100010", 12000, {2: "Lemken"})],
            sums_row({1: 0, 2: 12000, 3: 0, 4: 0}, 0, 0, 0),
            [print_row("2026-10-01 10:00:00", "01.10.2026", 10000)])),
        "ungueltige-felder.vera": encrypt(database(
            client("90007", name="Hof Ungueltig", plz="9199", street="Ohne Hausnummer"),
            [("2121002100010", 3000, {2: "Lemken"})], sums_row({1: 0, 2: 3000, 3: 0, 4: 0}, 0, 0, 0),
            [print_row("2026-10-01 10:00:00", "01.10.2026", 3000)])),
        "lange-notizen.vera": encrypt(database(
            client("90012", name="Hof Langnotiz", notes="Überlauf " + "x" * 8987 + "Ende"),
            [("2121002100010", 2000, {2: "Lemken"})], sums_row({1: 0, 2: 2000, 3: 0, 4: 0}, 0, 0, 0),
            [print_row("2026-10-01 10:00:00", "01.10.2026", 2000)])),
        "zwei-mandate.vera": encrypt(database(
            client("90008", name="Hof Doppelt"), [], sums_row({1: 0, 2: 0, 3: 0, 4: 0}, 0, 0, 0), [],
            extra_clients=[client("90009", name="Hof Doppelt Zwei")])),
        "falscher-schluessel.vera": encrypt(small("90010", 1000, "Hof Falsch"), WRONG_KEY),
    }
    files["varianten.vera"] = encrypt(variants())
    files["firma-konto.vera"] = encrypt(with_company("90016", "Hof Konto", "Agrar Konto GmbH"))
    files["langer-name.vera"] = encrypt(with_company("90017", "N" * 100, "G" * 100))
    files["abgelehnt-zeilen.vera"] = encrypt(rejected_rows())
    files["viele-zeilen.vera"] = encrypt(many_rows(2100))
    gueltig = files["gueltig-1.vera"]
    files["beschaedigt.vera"] = gueltig[:PAGE] + bytes(len(gueltig) - PAGE)
    files["pdf-als.vera"] = b"%PDF-1.7\n" + bytes(PAGE - 9)
    plain = farm("90011")
    files["sqlite-zyklus.vera"] = encrypt(sqlite_cycle(plain))
    files["sqlite-tiefe.vera"] = encrypt(sqlite_deep(plain))
    files["sqlite-laenge.vera"] = encrypt(sqlite_length(plain))
    for name, data in files.items():
        write(name, data)

    write("zip-bombe.zip", zip_bomb())
    write("verhaeltnis.zip", zip_with([("nullen.vera", bytes(1536 * 1024))]))
    write("viele-eintraege.zip", zip_with([(f"{i:03d}.vera", b"x") for i in range(501)]))
    write("pfad.zip", zip_with([
        ("../boese.vera", files["gueltig-2.vera"]),
        ("/absolut.vera", files["gueltig-2.vera"]),
        ("C:/laufwerk.vera", files["gueltig-2.vera"]),
        ("a/../../zurueck.vera", files["gueltig-2.vera"]),
        ("ordner/gueltig-3.vera", files["gueltig-3.vera"]),
    ], zipfile.ZIP_STORED))

    package = io.BytesIO()
    with zipfile.ZipFile(package, "w", zipfile.ZIP_DEFLATED) as z:
        for name in ("gueltig-1.vera", "gueltig-2.vera", "gueltig-3.vera", "beschaedigt.vera",
                     "ohne-ausdruck.vera", "ohne-nummer.vera"):
            z.writestr(f"Backup VERA Test/{name}", files[name])
        z.writestr("Backup VERA Test/vera.pref", b"Einstellungen des Altsystems")
    write("paket.zip", package.getvalue())

    many = io.BytesIO()
    with zipfile.ZipFile(many, "w", zipfile.ZIP_STORED) as z:
        for i in range(100):
            z.writestr(f"{91000 + i}.vera", encrypt(small(str(91000 + i), 1000 + i, f"Hof Last {i}")))
    write("paket-100.zip", many.getvalue())


if __name__ == "__main__":
    main()
