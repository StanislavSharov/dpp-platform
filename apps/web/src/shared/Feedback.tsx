import { errorMessage } from './api/errorMessage';
export function ErrorNotice({ error }: { error: unknown }) {
  return error ? <div className="form-error" role="alert">{errorMessage(error)}</div> : null;
}
