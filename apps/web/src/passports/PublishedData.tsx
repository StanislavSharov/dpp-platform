import { isObject, isLosslessNumber, stringifyJson } from '../shared/json';
import type { JsonValue } from '../shared/json';

export function PublishedData({ value, depth = 0 }: { value: JsonValue; depth?: number }) {
  if (depth > 12) return <pre className="passport-json">{stringifyJson(value, 2)}</pre>;
  if (isLosslessNumber(value)) return <span>{value.value}</span>;
  if (Array.isArray(value)) return value.length ? <ol className="published-list">{value.map((entry, index) => <li key={index}><PublishedData value={entry} depth={depth + 1} /></li>)}</ol> : <span>Empty list</span>;
  if (isObject(value)) return Object.keys(value).length ? <dl className="published-object">{Object.entries(value).map(([name, entry]) => <div key={name}><dt>{name}</dt><dd><PublishedData value={entry} depth={depth + 1} /></dd></div>)}</dl> : <span>Empty object</span>;
  return <span className="published-value">{value === null ? 'null' : typeof value === 'boolean' ? (value ? 'True' : 'False') : value === '' ? 'Empty string' : String(value)}</span>;
}
