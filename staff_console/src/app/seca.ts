const months = 'Jan Feb Mar Apr May Jun Jul Aug Sep Oct Nov Dec'.split(' ');

function dateOf(value: string) {
  const match = /^(\d{1,2}) ([A-Za-z]{3}) (\d{4}) at \d{2}:\d{2}$/.exec(value);
  if (!match) throw Error('Unexpected seca date');
  const [, day, month, year] = match;
  const iso = [year, String(months.indexOf(month) + 1).padStart(2, '0'), day.padStart(2, '0')].join(
    '-',
  );
  if (new Date(iso).toISOString().slice(0, 10) !== iso) throw Error('Invalid date');
  return iso;
}

// seca TableView uses quoted fields, including empty cells. Never join values across visits.
export function seca(text: string) {
  const [header, ...rows] = text
    .trim()
    .split(/\r?\n/)
    .map((line) => {
      if (!/^"([^"]|"")*"(,"([^"]|"")*")*$/.test(line)) throw Error('Invalid CSV');
      return line
        .slice(1, -1)
        .split('","')
        .map((x) => x.replaceAll('""', '"'));
    });
  if (
    header[0] !== 'Wert' ||
    header[1] !== 'Einheit' ||
    header.length < 3 ||
    rows.some((r) => r.length !== header.length)
  )
    throw Error('Expected seca TableView');
  return header
    .slice(2)
    .map((label, index) => {
      const read = (key: string, unit = 'kg') => {
        const matches = rows.filter((r) => r[0] === key);
        if (!matches.length) return null;
        if (matches.length !== 1 || matches[0][1] !== unit) throw Error('Unexpected unit');
        const cell = matches[0][index + 2].trim().replace(',', '.');
        if (!cell) return null;
        if (!/^\d+(\.\d+)?$/.test(cell)) throw Error('Invalid number');
        return Number(cell);
      };
      return {
        label,
        date: dateOf(label),
        weight: read('Gewicht'),
        muscle: read('Skelettmuskelmasse'),
        fat: read('Fettmasse'),
        visceral: read('Viszerales Fett', 'Liter'),
      };
    })
    .filter((x) => x.weight && x.weight > 0);
}
