import { usePermissions } from '../access/access';
import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router';
import { useQuery } from '@tanstack/react-query';
import { useCatalogScope } from './useCatalog';
import { useBatch } from './catalogRouteContext';
import { catalogApi } from './catalogApi';
import { ItemForm } from './CatalogForms';
import { DeleteAction, Details, QueryMessage } from './CatalogUI';

export function ItemList() {
  const { canEdit } = usePermissions();
  const { product, batch } = useBatch();
  const { organizationId, key } = useCatalogScope();
  const query = useQuery({ queryKey: [...key, 'product', product.id, 'batch', batch.id, 'items'], queryFn: ({ signal }) => catalogApi.items(organizationId, batch.id, signal) });
  const [creating, setCreating] = useState(false);
  const navigate = useNavigate();
  return <>
    <div className="catalog-toolbar"><h2>Product items</h2>{canEdit && <button className="secondary-button" disabled={creating} onClick={() => setCreating(true)}>Create item</button>}</div>
    {canEdit && creating && <section className="panel"><ItemForm batchId={batch.id} cancel={() => setCreating(false)} done={item => navigate(`/products/${product.id}/batches/${batch.id}/items/${item.id}`)} /></section>}
    <QueryMessage pending={query.isPending} error={query.error} retry={() => { void query.refetch(); }} fetching={query.isFetching} />
    {!query.isPending && !query.error && (!query.data?.length ? <p>No product items in this batch.</p> : <div className="panel table-scroll" tabIndex={0} role="region" aria-label="Product items"><table><thead><tr><th scope="col">Serial number</th><th scope="col">Item ID</th><th scope="col">Updated</th></tr></thead><tbody>{query.data.map(item => <tr key={item.id}><td><Link to={`items/${item.id}`}>{item.serialNumber}</Link></td><td>{item.id}</td><td>{new Date(item.updatedAt).toLocaleString()}</td></tr>)}</tbody></table></div>)}
  </>;
}

export function ItemDetailPage() {
  const { canEdit, canManage } = usePermissions();
  const { product, batch } = useBatch();
  const { itemId = '' } = useParams();
  const { organizationId, key } = useCatalogScope();
  const query = useQuery({ queryKey: [...key, 'product', product.id, 'batch', batch.id, 'item', itemId], queryFn: ({ signal }) => catalogApi.item(organizationId, batch.id, itemId, signal) });
  const [editing, setEditing] = useState(false);
  const navigate = useNavigate();
  if (query.isPending || query.error || !query.data) return <QueryMessage pending={query.isPending} error={query.error} retry={() => { void query.refetch(); }} fetching={query.isFetching} />;
  const item = query.data;
  return <section className="panel"><div className="panel-heading"><h2>Item {item.serialNumber}</h2><div className="catalog-actions">{canEdit && <button className="secondary-button" disabled={editing} onClick={() => setEditing(true)}>Edit item</button>}{canManage && <DeleteAction name={item.serialNumber} remove={signal => catalogApi.deleteItem(organizationId, item.id, signal)} done={() => navigate(`/products/${product.id}/batches/${batch.id}`, { replace: true })} />}</div></div>
    {canEdit && editing ? <ItemForm key={item.id} batchId={batch.id} item={item} cancel={() => setEditing(false)} done={() => setEditing(false)} /> : <Details entries={[
      ['Serial number', item.serialNumber], ['Batch', <Link key="batch-link" to={`/products/${product.id}/batches/${batch.id}`}>{batch.batchNumber}</Link>], ['Item ID', item.id], ['Product ID', item.productId], ['Created', new Date(item.createdAt).toLocaleString()], ['Updated', new Date(item.updatedAt).toLocaleString()],
    ]} />}
  </section>;
}
