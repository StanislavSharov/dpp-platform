import type { CsvError, CsvHeaderResult, CsvReadResult } from './bulkImportTypes';

export function CsvErrors({ errors, label }: { errors: CsvError[]; label: string }) {
  return errors.length ? <div role="alert"><h3>{label}</h3><ul>{errors.map((error, index) => <li key={index}><strong>{error.code}</strong>{error.column !== null ? ` (column ${error.column})` : ''}: {error.message}</li>)}</ul></div> : null;
}
export function CsvPreview({ headers, preview }: { headers?: CsvHeaderResult; preview?: CsvReadResult }) {
  const displayed = headers?.headers ?? preview?.header.headers ?? [];
  return <section className="panel section-body"><h2>CSV structure and sample</h2>
    <p>The Backend returns up to two sample data rows, not the entire file. A valid preview does not guarantee full-file validity.</p>
    {headers && <CsvErrors errors={headers.errors} label="Header endpoint errors" />}
    {preview && <><CsvErrors errors={preview.header.errors} label="Preview header errors" /><CsvErrors errors={preview.errors} label="File errors" /></>}
    {displayed.length ? <div className="table-scroll" tabIndex={0} role="region" aria-label="CSV headers"><table><thead><tr><th scope="col">Column</th><th scope="col">Header</th></tr></thead><tbody>{displayed.map((header, index) => <tr key={index}><td>{index + 1}</td><td>{header || '(blank)'}</td></tr>)}</tbody></table></div> : <p>No headers available.</p>}
    {preview?.rows.length ? <div className="table-scroll" tabIndex={0} role="region" aria-label="CSV sample rows"><table><thead><tr><th scope="col">Record</th>{Array.from({ length: Math.max(preview.header.headers.length, ...preview.rows.map(row => row.values.length)) }, (_, index) => <th scope="col" key={index}>{preview.header.headers[index] || `Extra column ${index + 1}`}</th>)}<th scope="col">Errors</th></tr></thead><tbody>{preview.rows.map(row => <tr key={row.rowNumber}><th scope="row">{row.rowNumber}</th>{Array.from({ length: Math.max(preview.header.headers.length, ...preview.rows.map(entry => entry.values.length)) }, (_, index) => <td key={index}>{row.values[index] ?? '(missing)'}</td>)}<td><CsvErrors errors={row.errors} label={`Record ${row.rowNumber}`} />{!row.errors.length && 'None in sample'}</td></tr>)}</tbody></table></div> : preview && <p>No sample data rows. At least one data row is required for import.</p>}
    <p className="field-help">Record numbers include the header as record 1; quoted multiline fields can span several physical lines. CSV must use UTF-8 and comma-separated RFC 4180 syntax.</p>
  </section>;
}
