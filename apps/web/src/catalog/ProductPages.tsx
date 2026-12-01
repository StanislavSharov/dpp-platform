import { usePermissions } from '../access/access';
import { useState } from 'react';
import { Link, NavLink, Outlet, useNavigate, useParams } from 'react-router';
import { useQuery } from '@tanstack/react-query';
import { useOrganization } from '../organizations/useOrganization';
import { useCatalogScope } from './useCatalog';
import { catalogApi } from './catalogApi';
import { useCategories, useProduct } from './catalogRouteContext';
import { CreateProductForm, EditProductForm } from './CatalogForms';
import { useConfirmLeave } from '../shared/unsavedChangesContext';
import { DeleteAction, Details, QueryMessage } from './CatalogUI';

export function CatalogGate() {

  const workspace = useOrganization();
  if (workspace.isPending || workspace.error) return <QueryMessage pending={workspace.isPending} error={workspace.error} retry={workspace.reload} fetching={workspace.isFetching} />;
  if (!workspace.activeOrganization) return <><h1>Product catalog</h1><p>Select or create an organization to open its product catalog.</p><Link to="/organizations">Open organizations</Link></>;
  return <div key={workspace.activeOrganization.id} className="catalog-workspace">
    <p className="breadcrumb">Organization: {workspace.activeOrganization.name}</p>
    <Outlet />
    <p className="catalog-permissions">Creating and editing requires OWNER, ADMIN or EDITOR. Deleting requires OWNER or ADMIN. Permissions are checked by the server.</p>
  </div>;
}

export function ProductListPage() {
  const { canEdit } = usePermissions();
  const { organizationId, key } = useCatalogScope();
  const query = useQuery({ queryKey: [...key, 'products'], queryFn: ({ signal }) => catalogApi.products(organizationId, signal) });
  const categories = useCategories();
  const [creating, setCreating] = useState(false);
  const confirmLeave = useConfirmLeave();
  const navigate = useNavigate();
  return <>
    <div className="page-heading"><h1>Product catalog</h1><p>Products belonging to the active organization.</p></div>
    <div className="catalog-toolbar">{canEdit && <button className="secondary-button" onClick={() => setCreating(true)} disabled={creating}>Create product</button>}<Link className="secondary-button" to="/bulk-imports">CSV import status</Link><button className="secondary-button" onClick={() => { void query.refetch(); }} disabled={query.isFetching || !!query.error}>Refresh</button></div>
    {canEdit && creating && <section className="panel section-body"><div className="form-field"><label htmlFor="product-creation-method">How would you like to add products?</label><select id="product-creation-method" value="manual" onChange={event => { if (event.target.value === 'csv' && confirmLeave()) navigate('/bulk-imports'); }}><option value="manual">Enter one product manually</option><option value="csv">Import products from CSV</option></select><p>CSV import creates a product and a populated passport draft for each row.</p></div><QueryMessage pending={categories.isPending} error={categories.error} retry={() => { void categories.refetch(); }} fetching={categories.isFetching} />
      {!categories.isPending && !categories.error && <CreateProductForm categories={categories.data ?? []} cancel={() => setCreating(false)} done={product => navigate(`/products/${product.id}`)} />}
      {(categories.isPending || categories.error) && <button className="secondary-button" onClick={() => setCreating(false)}>Cancel</button>}
    </section>}
    <QueryMessage pending={query.isPending} error={query.error} retry={() => { void query.refetch(); }} fetching={query.isFetching} />
    {!query.isPending && !query.error && <section className="panel"><div className="panel-heading"><h2>Products ({query.data?.length ?? 0})</h2></div>
      {!query.data?.length ? <p className="section-body">No products yet. Create the first product for this organization.</p> : <div className="table-scroll" tabIndex={0} role="region" aria-label="Products"><table><thead><tr><th scope="col">Name</th><th scope="col">Identifier</th><th scope="col">Category</th><th scope="col">Updated</th></tr></thead><tbody>{query.data.map(product => <tr key={product.id}>
        <td><Link to={product.id}>{product.name}</Link></td><td>{product.identifier}</td><td>{categories.data?.find(category => category.id === product.categoryId)?.name ?? product.categoryId}</td><td>{new Date(product.updatedAt).toLocaleString()}</td>
      </tr>)}</tbody></table></div>}
    </section>}
  </>;
}

export function ProductLayout() {

  const { productId = '' } = useParams();
  const { organizationId, key } = useCatalogScope();
  const query = useQuery({ queryKey: [...key, 'product', productId], queryFn: ({ signal }) => catalogApi.product(organizationId, productId, signal) });
  const categories = useCategories();
  if (query.isPending || query.error || !query.data) return <><Link to="/products">Back to products</Link><QueryMessage pending={query.isPending} error={query.error} retry={() => { void query.refetch(); }} fetching={query.isFetching} /></>;
  const category = categories.data?.find(entry => entry.id === query.data.categoryId);
  return <>
    <p className="breadcrumb"><Link to="/products">Products</Link> / {query.data.identifier}</p>
    <div className="page-heading"><h1>{query.data.name}</h1><p>{category?.name ?? query.data.categoryId}</p></div>
    <nav className="catalog-tabs" aria-label="Product navigation"><NavLink to={`/products/${productId}`} end>Details</NavLink><NavLink to={`/products/${productId}/battery`}>Battery data</NavLink><NavLink to={`/products/${productId}/batches`}>Batches</NavLink><NavLink to={`/products/${productId}/passport`}>Passport</NavLink></nav>
    <Outlet key={productId} context={{ product: query.data, category, categoryError: categories.error, categoriesPending: categories.isPending, retryCategories: () => { void categories.refetch(); } }} />
  </>;
}

export function ProductOverviewPage() {
  const { canEdit, canManage } = usePermissions();
  const { product, category } = useProduct();
  const { organizationId } = useCatalogScope();
  const [editing, setEditing] = useState(false);
  const navigate = useNavigate();
  return <section className="panel"><div className="panel-heading"><h2>Product details</h2><div className="catalog-actions">{canEdit && <button className="secondary-button" disabled={editing} onClick={() => setEditing(true)}>Edit product</button>}{canManage && <DeleteAction name={product.name} remove={signal => catalogApi.deleteProduct(organizationId, product.id, signal)} done={() => navigate('/products', { replace: true })} />}</div></div>
    {canEdit && editing ? <EditProductForm product={product} cancel={() => setEditing(false)} /> : <Details entries={[
      ['Identifier', product.identifier], ['Category', category ? `${category.name} (${category.code})` : product.categoryId], ['Description', product.description || '—'], ['Product ID', product.id], ['Created', new Date(product.createdAt).toLocaleString()], ['Updated', new Date(product.updatedAt).toLocaleString()],
    ]} />}
  </section>;
}
