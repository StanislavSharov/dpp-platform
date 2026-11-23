import { usePermissions } from '../access/access';
import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { useCatalogScope } from './useCatalog';
import { useProduct } from './catalogRouteContext';
import { catalogApi } from './catalogApi';
import { BatteryForm } from './CatalogForms';
import { DeleteAction, Details, QueryMessage } from './CatalogUI';

export function BatteryPage() {
  const { canEdit, canManage } = usePermissions();
  const { product, category, categoryError, categoriesPending, retryCategories } = useProduct();
  const { organizationId, key } = useCatalogScope();
  const query = useQuery({ queryKey: [...key, 'product', product.id, 'battery'], queryFn: ({ signal }) => catalogApi.batteryData(organizationId, product.id, signal), enabled: category?.code === 'BATTERY' });
  const [editing, setEditing] = useState(false);
  if (categoriesPending || categoryError) return <QueryMessage pending={categoriesPending} error={categoryError} retry={retryCategories} />;
  if (!category) return <p>Product category is unavailable. <button className="secondary-button" onClick={retryCategories}>Reload category</button></p>;
  if (category.code !== 'BATTERY') return <p>Battery data is available only for products in the BATTERY category.</p>;
  if (query.isPending || query.error) return <QueryMessage pending={query.isPending} error={query.error} retry={() => { void query.refetch(); }} fetching={query.isFetching} />;
  const data = query.data?.[0];
  return <section className="panel"><div className="panel-heading"><h2>Battery product data</h2><div className="catalog-actions">{canEdit && <button className="secondary-button" disabled={editing} onClick={() => setEditing(true)}>{data ? 'Edit battery data' : 'Add battery data'}</button>}{data && canManage && <DeleteAction name={`battery data for ${product.identifier}`} remove={signal => catalogApi.deleteBattery(organizationId, data.id, signal)} done={() => setEditing(false)} />}</div></div>
    {canEdit && editing ? <BatteryForm productId={product.id} data={data} cancel={() => setEditing(false)} /> : data ? <Details entries={[
      ['Chemistry', data.chemistry], ['Nominal voltage (V)', data.nominalVoltage], ['Capacity (Ah)', data.capacityAh], ['Energy (Wh)', data.energyWh], ['Updated', new Date(data.updatedAt).toLocaleString()],
    ]} /> : <p className="section-body">No battery data has been added to this product.</p>}
  </section>;
}
