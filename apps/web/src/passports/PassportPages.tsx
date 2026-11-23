import { usePermissions } from '../access/access';
import { useState } from 'react';
import { Link, Outlet, useLocation, useNavigate, useParams } from 'react-router';
import { useQuery } from '@tanstack/react-query';
import { catalogApi } from '../catalog/catalogApi';
import type { Product } from '../catalog/catalogTypes';
import { useProduct } from '../catalog/catalogRouteContext';
import { DeleteAction, Details, QueryMessage } from '../catalog/CatalogUI';
import { useOrganization } from '../organizations/useOrganization';
import { ApiError } from '../shared/api/apiClient';
import { ErrorNotice } from '../shared/Feedback';
import { useRetryDelay } from '../shared/useRetryDelay';
import { passportApi } from './passportApi';
import { useDrafts, usePassport, usePassportMutation, usePassports, usePassportScope } from './usePassports';
import type { Passport } from './passportTypes';
import { MAX_DRAFTS } from './passportTypes';
import { CreateDraftForm } from './DraftForms';
import { usePassportContext } from './passportRouteContext';
import type { PassportContext } from './passportRouteContext';
import { PassportSharing } from './PassportSharing';

const isMissing = (error: unknown) => error instanceof ApiError && error.status === 404;
export function StatusBadge({ status }: { status: string }) { return <span className={`passport-status status-${status.toLowerCase()}`}>{status}</span>; }
export function PassportGate() {

  const workspace = useOrganization();
  if (workspace.isPending || workspace.error) return <QueryMessage pending={workspace.isPending} error={workspace.error} retry={workspace.reload} fetching={workspace.isFetching} />;
  if (!workspace.activeOrganization) return <><h1>Passport workspace</h1><p>Select or create an organization to manage passports.</p><Link to="/organizations">Open organizations</Link></>;
  return <div className="catalog-workspace passport-workspace" key={workspace.activeOrganization.id}><p className="breadcrumb">Organization: {workspace.activeOrganization.name}</p><Outlet /><p className="catalog-permissions">Creating passports and managing drafts requires OWNER, ADMIN or EDITOR. Deleting a passport requires OWNER or ADMIN. The server checks all permissions.</p></div>;
}
function ProductPassportPanel({ product }: { product: Product }) {
  const { canEdit } = usePermissions();
  const { organizationId, key } = usePassportScope();
  const navigate = useNavigate();
  const query = useQuery({ queryKey: [...key, 'product', product.id], queryFn: ({ signal }) => passportApi.forProduct(organizationId, product.id, signal) });
  const create = usePassportMutation<Passport, void>((_, signal) => passportApi.create(organizationId, product.id, signal), passport => navigate(`/passports/${passport.id}`));
  const delay = useRetryDelay(create.error);
  return <section className="panel section-body"><h2>Passport for {product.name}</h2>
    <p>Each product has one passport. Use its drafts to prepare changes.</p>
    <QueryMessage pending={query.isPending} error={isMissing(query.error) ? null : query.error} retry={() => { void query.refetch(); }} fetching={query.isFetching} />
    {query.data && !query.error && <><p>Status: <StatusBadge status={query.data.status} /></p><Link className="secondary-button" to={`/passports/${query.data.id}`}>Open passport</Link></>}
    {isMissing(query.error) && <><p>No passport exists for this product.</p>{canEdit && <button className="primary-button" disabled={create.isPending || delay > 0} onClick={() => create.mutate()}>{delay ? `Retry in ${delay}s` : create.isPending ? 'Creating…' : 'Create passport'}</button>}</>}
    <ErrorNotice error={create.error} />
    {create.error instanceof ApiError && create.error.status === 409 && <p>A passport may already exist. <button className="secondary-button" disabled={query.isFetching} onClick={() => { void query.refetch(); }}>Find existing passport</button></p>}
  </section>;
}
export function ProductPassportPage() { const { product } = useProduct(); return <ProductPassportPanel product={product} />; }
function CreatePassportForm() {

  const { organizationId, key } = usePassportScope();
  const products = useQuery({ queryKey: [...key, 'products'], queryFn: ({ signal }) => catalogApi.products(organizationId, signal) });
  const [productId, setProductId] = useState('');
  const selected = products.data?.find(product => product.id === productId);
  return <section className="panel section-body"><h2>Select a product</h2>
    <QueryMessage pending={products.isPending} error={products.error} retry={() => { void products.refetch(); }} fetching={products.isFetching} />
    {products.data && !products.error && (!products.data.length ? <p>No products yet. <Link to="/products">Open Product Catalog</Link> to create one.</p> : <div className="form-field"><label htmlFor="passport-product">Product</label><select id="passport-product" value={productId} onChange={event => setProductId(event.target.value)}><option value="">Select a product</option>{products.data.map(product => <option key={product.id} value={product.id}>{product.name} ({product.identifier})</option>)}</select></div>)}
    {selected && <ProductPassportPanel key={selected.id} product={selected} />}
  </section>;
}
export function PassportListPage() {
  const { canEdit } = usePermissions();
  const query = usePassports(); const [creating, setCreating] = useState(false);
  return <>
    <div className="page-heading"><h1>Passport workspace</h1><p>Manage product passports and working drafts for the active organization.</p></div>
    <div className="catalog-toolbar">{canEdit && <button className="secondary-button" onClick={() => setCreating(!creating)}>{creating ? 'Close creation' : 'Create passport'}</button>}<Link to="/products">Product Catalog</Link></div>
    {canEdit && creating && <CreatePassportForm />}
    <QueryMessage pending={query.isPending} error={query.error} retry={() => { void query.refetch(); }} fetching={query.isFetching} />
    {query.data && !query.error && <section className="panel"><div className="panel-heading"><h2>Passports ({query.data.length})</h2></div>
      {!query.data.length ? <p className="section-body">No passports yet. Create a passport for a product to start a draft.</p> : <div className="table-scroll" tabIndex={0} role="region" aria-label="Passports"><table><thead><tr><th scope="col">Passport</th><th scope="col">Product</th><th scope="col">Status</th><th scope="col">Updated</th></tr></thead><tbody>{query.data.map(passport => <tr key={passport.id}><td><Link to={`/passports/${passport.id}`}>{passport.id}</Link></td><td><Link to={`/products/${passport.productId}`}>{passport.productId}</Link></td><td><StatusBadge status={passport.status} /></td><td>{new Date(passport.updatedAt).toLocaleString()}</td></tr>)}</tbody></table></div>}
    </section>}
  </>;
}
export function PassportLayout() {

  const { passportId = '' } = useParams(); const query = usePassport(passportId);
  const { organizationId, key } = usePassportScope(); const productId = query.data?.productId ?? '';
  // PassportResponse has no organizationId: verify its product through the tenant-scoped Product endpoint.
  const product = useQuery({ queryKey: [...key, 'product-details', productId], queryFn: ({ signal }) => catalogApi.product(organizationId, productId, signal), enabled: !!productId });
  return <>
    <p className="breadcrumb"><Link to="/passports">Passports</Link>{query.data && <> / <Link to={`/passports/${passportId}`}>{passportId}</Link></>}</p>
    <QueryMessage pending={query.isPending} error={query.error} retry={() => { void query.refetch(); }} fetching={query.isFetching} />
    {query.data && <><QueryMessage pending={product.isPending} error={product.error} retry={() => { void product.refetch(); }} fetching={product.isFetching} />
      {product.data && <><div className="page-heading"><h1>Passport · {product.data.name}</h1><p><Link to={`/products/${productId}`}>{product.data.identifier}</Link> · <StatusBadge status={query.data.status} /></p></div>
        <Outlet key={passportId} context={{ passport: query.data, product: product.data } satisfies PassportContext} />
      </>}
    </>}
  </>;
}
export function PassportDetailsPage() {
  const { canEdit, canManage } = usePermissions();
  const { passport, product } = usePassportContext(); const { organizationId, key } = usePassportScope();
  const drafts = useDrafts(passport.id); const [creating, setCreating] = useState(false); const navigate = useNavigate();
  const location = useLocation();
  const full = (drafts.data?.length ?? 0) >= MAX_DRAFTS;
  const canDelete = passport.status === 'DRAFT' && passport.publishedData === null && drafts.isSuccess && !drafts.data.length;
  return <>
    <section className="panel"><div className="panel-heading"><h2>Passport details</h2>{canDelete && canManage && <DeleteAction name={`passport ${passport.id}`} queryKey={key} remove={signal => passportApi.delete(organizationId, passport.id, signal)} done={() => navigate('/passports', { replace: true })} />}</div>
      <Details entries={[
        ['Passport ID', passport.id], ['Product', <Link key="product" to={`/products/${product.id}`}>{product.name}</Link>], ['Status', <StatusBadge key="status" status={passport.status} />], ['Revision', passport.version], ['Created', new Date(passport.createdAt).toLocaleString()], ['Updated', new Date(passport.updatedAt).toLocaleString()],
      ]} />{!canDelete && <p className="section-body">Only a DRAFT passport with no published data and no drafts can be deleted.</p>}
    </section>
    {location.state?.published && passport.status === 'PUBLISHED' && <p role="status">Passport published successfully. The published draft has been removed.</p>}
    <PassportSharing passport={passport} />
    <div className="catalog-toolbar"><h2>Drafts ({drafts.data?.length ?? 0}/{MAX_DRAFTS})</h2>{canEdit && <button className="secondary-button" disabled={creating || full || !drafts.isSuccess} onClick={() => setCreating(true)}>Create draft</button>}</div>
    {full && <p role="status">This passport has reached the limit of {MAX_DRAFTS} drafts. Delete an unneeded draft before creating another.</p>}
    {canEdit && creating && <section className="panel"><CreateDraftForm passportId={passport.id} categoryId={product.categoryId} cancel={() => setCreating(false)} /></section>}
    <QueryMessage pending={drafts.isPending} error={drafts.error} retry={() => { void drafts.refetch(); }} fetching={drafts.isFetching} />
    {drafts.data && !drafts.error && (!drafts.data.length ? <p>No drafts yet. Create a draft using a schema for this product category.</p> : <div className="panel table-scroll" tabIndex={0} role="region" aria-label="Passport drafts"><table><thead><tr><th scope="col">Title</th><th scope="col">Status</th><th scope="col">Revision</th><th scope="col">Updated</th></tr></thead><tbody>{drafts.data.map(draft => <tr key={draft.id}><td><Link to={`/passports/${passport.id}/drafts/${draft.id}`}>{draft.title}</Link></td><td><StatusBadge status={draft.status} /></td><td>{draft.version}</td><td>{new Date(draft.updatedAt).toLocaleString()}</td></tr>)}</tbody></table></div>)}
  </>;
}
