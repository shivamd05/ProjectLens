"""Reproduce the review-only CSV from the official six-page group list PDF.

Run: python database/extract_allocation_preview.py "path/to/total groups.pdf"
The guide list below was transcribed from the merged guide cells and checked
against the rendered pages. Never import the output without admin review.
"""
import csv
import re
import sys
from pathlib import Path
from pypdf import PdfReader

GUIDES = [
    'Dr. Madhuri A. Potey', 'Dr. Dhanashree A. Phalke', 'Mrs. Soudamini T. Somvanshi',
    'Dr. Nilam S. Patil', 'Dr. Vaishali L. Kolhe', 'Dr. Deepali M. Gohil',
    'Dr. Deepali D. Rane', 'Dr. Snehal Sarangi', 'Dr. Madhuri A. Potey',
    'Mrs. Soudamini T. Somvanshi', 'Dr. Snehal Sarangi', 'Dr. Vaishali L. Kolhe',
    'Dr. Deepali D. Rane', 'Dr. Snehal Sarangi', 'Dr. Nilam S. Patil',
    'Dr. Deepali M. Gohil', 'Dr. Nilam S. Patil', 'Mrs. Soudamini T. Somvanshi',
    'Dr. Snehal Sarangi', 'Dr. Madhuri A. Potey', 'Dr. Deepali M. Gohil',
    'Dr. Vaishali L. Kolhe', 'Dr. Deepali D. Rane', 'Dr. Dhanashree A. Phalke',
    'Dr. Dhanashree A. Phalke', 'Dr. Dhanashree A. Phalke', 'Dr. Vaishali L. Kolhe',
    'Mrs. Soudamini T. Somvanshi', 'Dr. Deepali M. Gohil', 'Dr. Deepali D. Rane',
    'Dr. Nilam S. Patil', 'Dr. Snehal Sarangi', 'Dr. Snehal Sarangi',
    'Ms. Supriya B. Sathe', 'Dr. Madhuri A. Potey', 'Dr. Dhanashree A. Phalke',
    'Dr. Vaishali L. Kolhe', 'Mrs. Soudamini T. Somvanshi', 'Dr. Deepali M. Gohil',
    'Dr. Nilam S. Patil', 'Dr. Snehal Sarangi', 'Dr. Madhuri A. Potey',
    'Dr. Vaishali L. Kolhe', 'Mrs. Soudamini T. Somvanshi', 'Dr. Deepali M. Gohil',
    'Dr. Nilam S. Patil', 'Dr. Madhuri A. Potey', 'Mrs. Yasmin S. Khan',
    'Mrs. Yasmin S. Khan', 'Mrs. Rushali S. Navale',
]

def main(pdf_path):
    reader = PdfReader(pdf_path)
    assert len(reader.pages) == 6
    rows = []
    markers = []
    for page_number, page in enumerate(reader.pages, 1):
        for line in page.extract_text(extraction_mode='layout').splitlines():
            match = re.match(r'^\s*(\d+)\s+(BECO\S+)\s+(.+)$', line)
            if not match:
                continue
            serial, roll, rest = match.groups()
            name = re.split(r'\s{2,}', rest.strip())[0]
            marker = re.match(r'^(.*?)(\d{1,2})$', name)
            if marker:
                name = marker.group(1)
                markers.append((int(marker.group(2)), int(serial)))
            rows.append({'source_page': page_number, 'source_row': int(serial),
                         'roll_number': roll, 'student_name': name})
    assert len(rows) == 196 and markers == [(i, serial) for i, serial in enumerate((m[1] for m in markers), 1)]
    starts = {serial - 1: group for group, serial in markers}
    assert len(starts) == 50 and len(GUIDES) == 50
    group = 0
    for row in rows:
        group = starts.get(row['source_row'], group)
        row.update(group_number=group, faculty_guide_name=GUIDES[group - 1],
                   academic_year='2026-2027', branch='Computer Engineering',
                   division=re.search(r'^BECO2627([ABC])\d{3}$', row['roll_number']).group(1)
                   if re.fullmatch(r'BECO2627[ABC]\d{3}', row['roll_number']) else '',
                   verification_note='Incomplete roll number in PDF; verify before import'
                   if not re.fullmatch(r'BECO2627[ABC]\d{3}', row['roll_number']) else '')
    assert [r['source_row'] for r in rows] == list(range(1, 197))
    assert [r['source_row'] for r in rows if r['verification_note']] == [133, 191, 192]
    out = Path(__file__).with_name('allocation_2026_2027_review.csv')
    fields = ['source_page', 'source_row', 'roll_number', 'student_name', 'division',
              'branch', 'academic_year', 'group_number', 'faculty_guide_name', 'verification_note']
    with out.open('w', newline='', encoding='utf-8-sig') as handle:
        writer = csv.DictWriter(handle, fieldnames=fields)
        writer.writeheader()
        writer.writerows(rows)
    print(f'{len(rows)} students, {len(GUIDES)} groups, 3 incomplete roll numbers: {out}')

if __name__ == '__main__':
    main(sys.argv[1])
