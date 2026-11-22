import { Link, useParams } from 'react-router';
import { useQuery } from '@tanstack/react-query';
import { passportApi } from '../passports/passportApi';
import { PublishedData } from '../passports/PublishedData';
import { QueryMessage, Details } from '../catalog/CatalogUI';
import { ApiError } from '../shared/api/apiClient';

export function PublicPassportPage() {
  const { passportId = '' } = useParams();
  const query = useQuery({ queryKey: ['public-passport', passportId], queryFn: ({ signal }) => passportApi.public(passportId, signal), staleTime: 0 });
  const missing = query.error instanceof ApiError && query.error.status === 404;
  return <main className="public-passport-page"><p className="eyebrow">Public Digital Product Passport</p>
    {missing ? <section className="panel section-body"><h1>Passport not available</h1><p>This passport does not exist or has not been published.</p></section> : <QueryMessage pending={query.isPending} error={query.error} retry={() => { void query.refetch(); }} fetching={query.isFetching} />}
    {query.data && !query.error && <>
      <div className="page-heading"><h1>{query.data.productName}</h1><p>{query.data.productIdentifier}</p></div>
      <section className="panel"><div className="panel-heading"><h2>Publication details</h2></div><Details entries={[
        ['Passport ID', query.data.id], ['Product ID', query.data.productId], ['Schema version ID', query.data.publishedSchemaVersionId], ['Published', new Date(query.data.publishedAt).toLocaleString()],
      ]} /></section>
      <section className="panel section-body"><h2>Published product data</h2><PublishedData value={query.data.publishedData} /></section>
    </>}
    <p><Link to="/login">Sign in to DPP Console</Link></p>
  </main>;
}
