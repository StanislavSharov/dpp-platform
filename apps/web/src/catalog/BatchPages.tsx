import { usePermissions } from '../access/access';
import { useState } from 'react';
import { Link, Outlet, useNavigate, useParams } from 'react-router';
import { useQuery } from '@tanstack/react-query';
import { useCatalogScope } from './useCatalog';
import { useProduct, useBatch } from './catalogRouteContext';
import { catalogApi } from './catalogApi';
import { BatchForm } from './CatalogForms';
import { DeleteAction, Details, QueryMessage } from './CatalogUI';
import { ItemList } from './ItemPages';

export function BatchListPage() {
  const { canEdit } = usePermissions();
  const { product } = useProduct();
  const { organizationId, key } = useCatalogScope();
  const query = useQuery({ queryKey: [...key, 'product', product.id, 'batches'], queryFn: ({ signal }) => catalogApi.batches(organizationId, product.id, signal) });
  const [creating, setCreating] = useState(false);
  const navigate = useNavigate();
  return <>
    <div className="catalog-toolbar"><h2>Production batches</h2>{canEdit && <button className="secondary-button" disabled={creating} onClick={() => setCreating(true)}>Create batch</button>}</div>
    {canEdit && creating && <section className="panel"><BatchForm productId={product.id} cancel={() => setCreating(false)} done={batch => navigate(`/products/${product.id}/batches/${batch.id}`)} /></section>}
    <QueryMessage pending={query.isPending} error={query.error} retry={() => { void query.refetch(); }} fetching={query.isFetching} />
    {!query.isPending && !query.error && (!query.data?.length ? <p>No batches yet. Create a batch to manage individual product items.</p> : <div className="panel table-scroll" tabIndex={0} role="region" aria-label="Production batches"><table><thead><tr><th scope="col">Batch number</th><th scope="col">Manufactured</th><th scope="col">Updated</th></tr></thead><tbody>{query.data.map(batch => <tr key={batch.id}><td><Link to={batch.id}>{batch.batchNumber}</Link></td><td>{batch.manufacturedAt ?? '—'}</td><td>{new Date(batch.updatedAt).toLocaleString()}</td></tr>)}</tbody></table></div>)}
  </>;
}

export function BatchLayout() {

  const productContext = useProduct();
  const { batchId = '' } = useParams();
  const { organizationId, key } = useCatalogScope();
  const query = useQuery({ queryKey: [...key, 'product', productContext.product.id, 'batch', batchId], queryFn: ({ signal }) => catalogApi.batch(organizationId, productContext.product.id, batchId, signal) });
  if (query.isPending || query.error || !query.data) return <><Link to={`/products/${productContext.product.id}/batches`}>Back to batches</Link><QueryMessage pending={query.isPending} error={query.error} retry={() => { void query.refetch(); }} fetching={query.isFetching} /></>;
  return <><p className="breadcrumb"><Link to={`/products/${productContext.product.id}/batches`}>Batches</Link> / <Link to={`/products/${productContext.product.id}/batches/${batchId}`}>{query.data.batchNumber}</Link></p><Outlet key={batchId} context={{ ...productContext, batch: query.data }} /></>;
}

export function BatchOverviewPage() {
  const { canEdit, canManage } = usePermissions();
  const { product, batch } = useBatch();
  const { organizationId } = useCatalogScope();
  const [editing, setEditing] = useState(false);
  const navigate = useNavigate();
  return <>
    <section className="panel"><div className="panel-heading"><h2>Batch {batch.batchNumber}</h2><div className="catalog-actions">{canEdit && <button className="secondary-button" disabled={editing} onClick={() => setEditing(true)}>Edit batch</button>}{canManage && <DeleteAction name={batch.batchNumber} remove={signal => catalogApi.deleteBatch(organizationId, batch.id, signal)} done={() => navigate(`/products/${product.id}/batches`, { replace: true })} />}</div></div>
      {canEdit && editing ? <BatchForm productId={product.id} batch={batch} cancel={() => setEditing(false)} done={() => setEditing(false)} /> : <Details entries={[
        ['Batch number', batch.batchNumber], ['Manufactured date', batch.manufacturedAt], ['Batch ID', batch.id], ['Updated', new Date(batch.updatedAt).toLocaleString()],
      ]} />}
    </section><ItemList />
  </>;
}
