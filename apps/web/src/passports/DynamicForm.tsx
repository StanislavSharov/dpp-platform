import { useCallback, useEffect, useRef, useState } from 'react';
import { LosslessNumber, equalJson, isLosslessNumber, isObject, stringifyJson } from '../shared/json';
import type { JsonObject, JsonValue } from '../shared/json';
import type { ValidationError } from './passportTypes';
import { countLimit, errorPointer, fieldId, initialValue, localHints, numberText, numericHints, pointer, schemaOf, schemaType, unsupported } from './schemaForm';
import type { Schema } from './schemaForm';

function NumericInput({ value, onChange, disabled, id, describedBy, invalid, pending }: { value: string; onChange: (value: JsonValue | undefined) => void; disabled: boolean; id: string; describedBy: string; invalid: boolean; pending: (path: string, pending: boolean) => void }) {
  const [buffer, setBuffer] = useState<{ source: string; text: string } | null>(null);
  const text = buffer?.source === value ? buffer.text : value;
  useEffect(() => () => pending(id, false), [id, pending]);
  return <><input id={id} type="text" inputMode="decimal" value={text} disabled={disabled} aria-describedby={describedBy} aria-invalid={invalid || !!buffer} onChange={event => {
    const next = event.target.value;
    if (/^-?(?:0|[1-9]\d*)(?:\.\d+)?(?:[eE][+-]?\d+)?$/.test(next)) {
      setBuffer(null); pending(id, false); onChange(new LosslessNumber(next));
    } else { setBuffer({ source: value, text: next }); pending(id, true); }
  }} />{buffer && <p className="field-error" role="alert">Finish this JSON number before saving or switching modes. No value has been rounded.</p>}</>;
}
type NodeProps = { schema: Schema; value: JsonValue | undefined; onChange: (value: JsonValue | undefined) => void; path: string; name: string; required?: boolean; disabled: boolean; errors: ValidationError[]; pending: (path: string, value: boolean) => void; hasPending: boolean; depth: number };
function SchemaNode({ schema, value, onChange, path, name, required = false, disabled, errors, pending, hasPending, depth }: NodeProps) {
  const id = fieldId(path); const help = `${id}-help`;
  const definition = typeof schema === 'boolean' ? {} : schema;
  const title = typeof definition.title === 'string' ? definition.title : name;
  const type = schemaType(definition);
  const unsupportedKeys = unsupported(definition);
  const mapped = errors.filter(error => errorPointer(error.path) === path);
  const hints = localHints(definition, value);
  const readOnly = disabled || definition.readOnly === true || definition.const !== undefined;
  const description = typeof definition.description === 'string' ? definition.description : '';
  const unknownType = !['object', 'array', 'string', 'number', 'integer', 'boolean', 'null'].includes(type ?? '');
  const rawOnly = typeof schema === 'boolean' || unsupportedKeys.length > 0 || depth > 12 || (unknownType && !Array.isArray(definition.enum) && definition.const === undefined);
  const annotation = <div id={help} className="field-help">{description && <p>{description}</p>}
    {required && value === undefined && <p className="field-error">Required field is missing.</p>}
    {numericHints(definition).map(hint => <span className="schema-hint" key={hint}>{hint}</span>)}
    {['minLength', 'maxLength', 'pattern', 'format', 'minItems', 'maxItems', 'minProperties', 'maxProperties', 'uniqueItems'].filter(key => definition[key] !== undefined).map(key => <span className="schema-hint" key={key}>{key}: {stringifyJson(definition[key])}</span>)}
    {hints.map(hint => <p className="field-error" key={hint}>{hint}</p>)}
    {mapped.map((error, index) => <p className="field-error" key={index}>{error.message} ({error.keyword})</p>)}
  </div>;
  const changeProperty = (key: string, next: JsonValue | undefined) => {
    const object = { ...(isObject(value) ? value : {}) };
    if (next === undefined) delete object[key]; else Object.defineProperty(object, key, { value: next, writable: true, enumerable: true, configurable: true });
    onChange(object);
  };
  let control;
  if (rawOnly) control = <><p>Use advanced JSON for this field. {unsupportedKeys.length ? `Unsupported keywords: ${unsupportedKeys.join(', ')}.` : 'This schema shape is not rendered.'} Existing data is preserved.</p><pre className="passport-json">{value === undefined ? 'Not set' : stringifyJson(value, 2)}</pre></>;
  else if (value === undefined && (type === 'object' || type === 'array')) control = <button type="button" className="secondary-button" disabled={readOnly} onClick={() => onChange(initialValue(schema))}>Add {title}</button>;
  else if (definition.const !== undefined) control = <><p>Constant: {stringifyJson(definition.const)}</p><pre className="passport-json">{value === undefined ? 'Not set' : stringifyJson(value, 2)}</pre>{value === undefined && <button type="button" className="secondary-button" disabled={disabled} onClick={() => onChange(definition.const)}>Set constant</button>}</>;
  else if (Array.isArray(definition.enum)) {
    const options = definition.enum; const selected = options.findIndex(option => value !== undefined && equalJson(option, value));
    control = <select id={id} disabled={readOnly} aria-describedby={help} value={selected < 0 ? '' : String(selected)} onChange={event => onChange(event.target.value === '' ? undefined : options[Number(event.target.value)])}>
      <option value="">{value === undefined ? 'Not set' : `Current value not in enum: ${stringifyJson(value)}`}</option>{options.map((option, index) => <option key={index} value={index}>{typeof option === 'string' ? option : stringifyJson(option)}</option>)}
    </select>;
  } else if (type === 'object' && isObject(value)) {
    const properties = isObject(definition.properties) ? definition.properties : {};
    const requiredNames = Array.isArray(definition.required) ? definition.required : [];
    const unknown = Object.keys(value).filter(key => !Object.hasOwn(properties, key));
    control = <>
      {Object.entries(properties).map(([key, property]) => <SchemaNode key={key} schema={schemaOf(property)} value={Object.hasOwn(value, key) ? value[key] : undefined} onChange={next => changeProperty(key, next)} path={pointer(path, key)} name={key} required={requiredNames.includes(key)} disabled={readOnly} errors={errors} pending={pending} hasPending={hasPending} depth={depth + 1} />)}
      {unknown.length > 0 && <details open><summary>{unknown.length} additional fields preserved</summary><p>These fields are kept when you save. You can also inspect every field in Advanced JSON.{definition.additionalProperties === false && ' This template forbids additional fields here. They can be saved in a draft, but validation and publication will fail until the data conforms to the selected template.'}</p>
        {unknown.map(key => <SchemaNode key={key} schema={{ type: value[key] === null ? 'null' : isObject(value[key]) ? 'object' : Array.isArray(value[key]) ? 'array' : isLosslessNumber(value[key]) ? 'number' : typeof value[key] }} value={value[key]} onChange={next => changeProperty(key, next)} path={pointer(path, key)} name={key} disabled={readOnly} errors={errors} pending={pending} hasPending={hasPending} depth={depth + 1} />)}
      </details>}
      {!Object.keys(properties).length && <p>No named properties. Use advanced JSON to add data.</p>}
    </>;
  } else if (type === 'array' && Array.isArray(value)) {
    const min = countLimit(definition.minItems) ?? 0; const max = countLimit(definition.maxItems);
    const itemSchema = schemaOf(definition.items);
    control = <>
      {value.length === 0 && <p>No entries.</p>}
      {value.map((entry, index) => <div className="schema-array-entry" key={index}><SchemaNode schema={itemSchema} value={entry} onChange={next => { if (next !== undefined) onChange(value.map((item, i) => i === index ? next : item)); }} path={pointer(path, index)} name={`Entry ${index + 1}`} required disabled={readOnly} errors={errors} pending={pending} hasPending={hasPending} depth={depth + 1} /><button type="button" className="secondary-button" disabled={readOnly || hasPending || value.length <= min} onClick={() => { if (window.confirm(`Remove entry ${index + 1} and its data?`)) onChange(value.filter((_, i) => i !== index)); }}>Remove entry {index + 1}</button></div>)}
      <button type="button" className="secondary-button" disabled={readOnly || hasPending || itemSchema === false || (max !== undefined && value.length >= max)} onClick={() => onChange([...value, initialValue(itemSchema)])}>Add entry</button>
    </>;
  } else if (type === 'boolean' && (typeof value === 'boolean' || value === undefined)) control = <select id={id} value={value === undefined ? '' : String(value)} disabled={readOnly} aria-describedby={help} onChange={event => onChange(event.target.value === '' ? undefined : event.target.value === 'true')}><option value="">Not set</option><option value="true">True</option><option value="false">False</option></select>;
  else if ((type === 'number' || type === 'integer') && (value === undefined || isLosslessNumber(value) || typeof value === 'number')) control = <NumericInput id={id} value={numberText(value) ?? ''} disabled={readOnly} describedBy={help} invalid={mapped.length > 0 || hints.length > 0} pending={pending} onChange={onChange} />;
  else if (type === 'string' && (value === undefined || typeof value === 'string')) control = <input id={id} value={value ?? ''} disabled={readOnly} aria-describedby={help} aria-invalid={mapped.length > 0 || hints.length > 0} placeholder={value === undefined ? 'Not set' : undefined} onChange={event => onChange(event.target.value)} />;
  else if (type === 'null' && (value === undefined || value === null)) control = <><p>{value === null ? 'null' : 'Not set'}</p><button className="secondary-button" type="button" disabled={readOnly} onClick={() => onChange(null)}>Set null</button></>;
  else control = <><p>The current value does not match this field type. Use advanced JSON to correct it; it has not been converted or removed.</p><pre className="passport-json">{value === undefined ? 'Not set' : stringifyJson(value, 2)}</pre></>;
  const container = rawOnly || definition.const !== undefined || type === 'null' || (!Array.isArray(definition.enum) && (type === 'object' || type === 'array'));
  return <fieldset className="schema-field" id={container ? id : undefined} aria-describedby={help}>
    <legend>{title}{required ? ' *' : ''}</legend>
    {!container && <label className="sr-only" htmlFor={id}>{title}{required ? ' (required)' : ''}</label>}
    {annotation}{control}
    {!required && path && value !== undefined && <button className="secondary-button schema-unset" type="button" disabled={readOnly || hasPending} onClick={() => { if (window.confirm(`Remove ${title} and its data?`)) onChange(undefined); }}>Remove field</button>}
  </fieldset>;
}
export function DynamicForm({ schema, value, onChange, disabled, errors = [], onPendingChange }: { schema: JsonObject; value: JsonObject; onChange: (value: JsonObject) => void; disabled: boolean; errors?: ValidationError[]; onPendingChange: (pending: boolean) => void }) {
  const pendingFields = useRef(new Set<string>());
  const [hasPending, setHasPending] = useState(false);
  const pending = useCallback((path: string, active: boolean) => {
    if (active) pendingFields.current.add(path); else pendingFields.current.delete(path);
    const any = pendingFields.current.size > 0; setHasPending(any); onPendingChange(any);
  }, [onPendingChange]);
  return <div className="schema-form"><p className="field-help">Generated controls support a subset of Draft 2020-12. Required fields are marked *. Unknown data is preserved. Patterns, formats, uniqueness, multiples and complex rules are finally checked by the server; unsupported shapes use advanced JSON.</p>
    <SchemaNode schema={schema} value={value} onChange={next => { if (isObject(next)) onChange(next); }} path="" name="Passport data" required disabled={disabled} errors={errors} pending={pending} hasPending={hasPending} depth={0} />
    {hasPending && <p role="alert">Complete the unfinished number before saving, validating or switching modes.</p>}
  </div>;
}
