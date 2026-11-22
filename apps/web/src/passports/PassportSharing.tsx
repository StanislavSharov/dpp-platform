import { useEffect, useRef, useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Link } from 'react-router';
import { QueryMessage } from '../catalog/CatalogUI';
import { ApiError } from '../shared/api/apiClient';
import { passportApi } from './passportApi';
import { usePassportScope } from './usePassports';
import type { Passport } from './passportTypes';
import { PublishedData } from './PublishedData';

function QrImage({ blob, id }: { blob: Blob; id: string }) {
  const image = useRef<HTMLImageElement>(null); const link = useRef<HTMLAnchorElement>(null);
  const [failed, setFailed] = useState(false);
  useEffect(() => {
    const url = URL.createObjectURL(blob); const img = image.current; const anchor = link.current;
    if (img) img.src = url; if (anchor) anchor.href = url;
    return () => { img?.removeAttribute('src'); anchor?.removeAttribute('href'); URL.revokeObjectURL(url); };
  }, [blob]);
  return <div className="qr-preview"><img ref={image} alt="QR code for this published passport" width={240} height={240} onError={() => setFailed(true)} />{failed && <p role="alert">The QR preview could not be displayed.</p>}<a ref={link} className="secondary-button" download={`passport-${id}.png`}>Download PNG</a></div>;
}
export function PassportSharing({ passport }: { passport: Passport }) {
  const { key } = usePassportScope();
  const [copy, setCopy] = useState('');
  const query = useQuery({ queryKey: [...key, 'qr', passport.id, passport.publishedAt], queryFn: ({ signal }) => passportApi.qr(passport.id, signal), enabled: passport.status === 'PUBLISHED', staleTime: 0, gcTime: 0 });
  const path = `/p/${encodeURIComponent(passport.id)}`;
  const publicLink = new URL(path, window.location.origin).href;
  if (passport.status !== 'PUBLISHED') return null;
  return <section className="panel section-body"><h2>Published passport</h2><p>Published {passport.publishedAt ? new Date(passport.publishedAt).toLocaleString() : ''}. Anyone with the link can view this data.</p>
    <div className="catalog-actions"><Link className="secondary-button" to={path} target="_blank" rel="noopener noreferrer">Open public view</Link><button type="button" className="secondary-button" onClick={async () => {
      try { await navigator.clipboard.writeText(publicLink); setCopy('Public link copied.'); } catch { setCopy('Copy was unavailable. Select and copy the link below.'); }
    }}>Copy public link</button></div>
    <p className="public-link"><a href={publicLink} target="_blank" rel="noopener noreferrer">{publicLink}</a></p>{copy && <p role="status">{copy}</p>}
    {query.error instanceof ApiError && query.error.status === 404 ? <p role="alert">QR unavailable: the passport is missing or no longer published.</p> : <QueryMessage pending={query.isPending} error={query.error} retry={() => { void query.refetch(); }} fetching={query.isFetching} />}
    {query.data && !query.error && <QrImage blob={query.data} id={passport.id} />}
    {passport.publishedData && <details><summary>View current published data</summary><PublishedData value={passport.publishedData} /></details>}
  </section>;
}
