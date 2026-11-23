import { useUnsavedChanges } from '../shared/unsavedChangesContext';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { catalogApi } from './catalogApi';
import { useCatalogMutation, useCatalogScope } from './useCatalog';
import { productCreateSchema, productEditSchema, batteryFormSchema, batchFormSchema, itemFormSchema } from './catalogTypes';
import type { Category, Product, ProductCreate, ProductEdit, BatteryData, BatteryEdit, ProductBatch, BatchEdit, ProductItem, ItemEdit } from './catalogTypes';
import { Field, SaveActions } from './CatalogUI';
import { useRetryDelay } from '../shared/useRetryDelay';

export function CreateProductForm({ categories, cancel, done }: { categories: Category[]; cancel: () => void; done: (product: Product) => void }) {
  const { organizationId } = useCatalogScope();
  const form = useForm({ resolver: zodResolver(productCreateSchema), defaultValues: { name: '', identifier: '', description: '', categoryId: '' } });
  const guard = useUnsavedChanges(form.formState.isDirty);
  const mutation = useCatalogMutation((values: ProductCreate, signal) => catalogApi.createProduct(organizationId, values, signal));
  const delay = useRetryDelay(mutation.error);
  const activeCategories = categories.filter(category => category.active);
  return <form className="compact-form catalog-form" aria-label="Create product" noValidate onSubmit={form.handleSubmit(values => { if (!delay) mutation.mutate(values, { onSuccess: result => { guard.markSaved(); done(result); } }); })}>
    <h2>Create product</h2>
    <Field label="Product name" registration={form.register('name')} error={form.formState.errors.name?.message} disabled={mutation.isPending} />
    <Field label="Identifier" registration={form.register('identifier')} error={form.formState.errors.identifier?.message} disabled={mutation.isPending} />
    <div className="form-field"><label htmlFor="product-category">Category</label><select id="product-category" {...form.register('categoryId')} disabled={mutation.isPending} aria-invalid={!!form.formState.errors.categoryId} aria-describedby="category-error"><option value="">Select a category</option>{activeCategories.map(category => <option key={category.id} value={category.id}>{category.name} ({category.code})</option>)}</select><p id="category-error" className="field-error">{form.formState.errors.categoryId?.message}</p></div>
    {!activeCategories.length && <p>No active categories are available. Contact a system administrator.</p>}
    <Field label="Description (optional)" registration={form.register('description')} disabled={mutation.isPending} />
    <SaveActions pending={mutation.isPending} disabled={!activeCategories.length} error={mutation.error} cancel={() => { if (guard.confirmDiscard()) cancel(); }} label="Create product" />
  </form>;
}

export function EditProductForm({ product, cancel }: { product: Product; cancel: () => void }) {
  const { organizationId } = useCatalogScope();
  const form = useForm({ resolver: zodResolver(productEditSchema), defaultValues: { name: product.name, description: product.description ?? '' } });
  const guard = useUnsavedChanges(form.formState.isDirty);
  const mutation = useCatalogMutation((values: ProductEdit, signal) => catalogApi.updateProduct(organizationId, product.id, values, signal));
  const delay = useRetryDelay(mutation.error);
  return <form className="compact-form catalog-form" aria-label="Edit product" noValidate onSubmit={form.handleSubmit(values => { if (!delay) mutation.mutate(values, { onSuccess: () => { guard.markSaved(); cancel(); } }); })}>
    <h2>Edit product</h2><p>Identifier and category cannot be changed after creation.</p>
    <Field label="Product name" registration={form.register('name')} error={form.formState.errors.name?.message} disabled={mutation.isPending} />
    <Field label="Description (optional)" registration={form.register('description')} disabled={mutation.isPending} />
    <SaveActions pending={mutation.isPending} error={mutation.error} cancel={() => { if (guard.confirmDiscard()) cancel(); }} />
  </form>;
}

export function BatteryForm({ productId, data, cancel }: { productId: string; data?: BatteryData; cancel: () => void }) {
  const { organizationId } = useCatalogScope();
  const form = useForm({ resolver: zodResolver(batteryFormSchema), defaultValues: { chemistry: data?.chemistry ?? '', nominalVoltage: data?.nominalVoltage ?? '', capacityAh: data?.capacityAh ?? '', energyWh: data?.energyWh ?? '' } });
  const guard = useUnsavedChanges(form.formState.isDirty);
  const mutation = useCatalogMutation((values: BatteryEdit, signal) => data ? catalogApi.updateBattery(organizationId, data.id, values, signal) : catalogApi.createBattery(organizationId, productId, values, signal));
  const delay = useRetryDelay(mutation.error);
  return <form className="compact-form catalog-form" aria-label="Battery data" noValidate onSubmit={form.handleSubmit(values => { if (!delay) mutation.mutate(values, { onSuccess: () => { guard.markSaved(); cancel(); } }); })}>
    <h2>{data ? 'Edit' : 'Add'} battery data</h2>
    <Field label="Chemistry" registration={form.register('chemistry')} error={form.formState.errors.chemistry?.message} disabled={mutation.isPending} />
    <Field label="Nominal voltage (V)" inputMode="decimal" registration={form.register('nominalVoltage')} error={form.formState.errors.nominalVoltage?.message} disabled={mutation.isPending} />
    <Field label="Capacity (Ah)" inputMode="decimal" registration={form.register('capacityAh')} error={form.formState.errors.capacityAh?.message} disabled={mutation.isPending} />
    <Field label="Energy (Wh)" inputMode="decimal" registration={form.register('energyWh')} error={form.formState.errors.energyWh?.message} disabled={mutation.isPending} />
    <p className="field-help">Positive decimal values, up to 13 integer and 6 fractional digits.</p>
    <SaveActions pending={mutation.isPending} error={mutation.error} cancel={() => { if (guard.confirmDiscard()) cancel(); }} label={data ? 'Save changes' : 'Add battery data'} />
  </form>;
}

export function BatchForm({ productId, batch, cancel, done }: { productId: string; batch?: ProductBatch; cancel: () => void; done: (batch: ProductBatch) => void }) {
  const { organizationId } = useCatalogScope();
  const form = useForm({ resolver: zodResolver(batchFormSchema), defaultValues: { batchNumber: batch?.batchNumber ?? '', manufacturedAt: batch?.manufacturedAt ?? '' } });
  const guard = useUnsavedChanges(form.formState.isDirty);
  const mutation = useCatalogMutation((values: BatchEdit, signal) => batch ? catalogApi.updateBatch(organizationId, batch.id, values, signal) : catalogApi.createBatch(organizationId, productId, values, signal));
  const delay = useRetryDelay(mutation.error);
  return <form className="compact-form catalog-form" aria-label={batch ? 'Edit batch' : 'Create batch'} noValidate onSubmit={form.handleSubmit(values => { if (!delay) mutation.mutate(values, { onSuccess: result => { guard.markSaved(); done(result); } }); })}>
    <h2>{batch ? 'Edit' : 'Create'} batch</h2>
    <Field label="Batch number" registration={form.register('batchNumber')} error={form.formState.errors.batchNumber?.message} disabled={mutation.isPending} />
    <Field label="Manufactured date (optional)" type="date" registration={form.register('manufacturedAt')} error={form.formState.errors.manufacturedAt?.message} disabled={mutation.isPending} />
    <SaveActions pending={mutation.isPending} error={mutation.error} cancel={() => { if (guard.confirmDiscard()) cancel(); }} label={batch ? 'Save changes' : 'Create batch'} />
  </form>;
}

export function ItemForm({ batchId, item, cancel, done }: { batchId: string; item?: ProductItem; cancel: () => void; done: (item: ProductItem) => void }) {
  const { organizationId } = useCatalogScope();
  const form = useForm({ resolver: zodResolver(itemFormSchema), defaultValues: { serialNumber: item?.serialNumber ?? '' } });
  const guard = useUnsavedChanges(form.formState.isDirty);
  const mutation = useCatalogMutation((values: ItemEdit, signal) => item ? catalogApi.updateItem(organizationId, item.id, values, signal) : catalogApi.createItem(organizationId, batchId, values, signal));
  const delay = useRetryDelay(mutation.error);
  return <form className="compact-form catalog-form" aria-label={item ? 'Edit item' : 'Create item'} noValidate onSubmit={form.handleSubmit(values => { if (!delay) mutation.mutate(values, { onSuccess: result => { guard.markSaved(); done(result); } }); })}>
    <h2>{item ? 'Edit' : 'Create'} item</h2>
    <Field label="Serial number" registration={form.register('serialNumber')} error={form.formState.errors.serialNumber?.message} disabled={mutation.isPending} />
    <p className="field-help">The serial number must be unique across all batches of this product.</p>
    <SaveActions pending={mutation.isPending} error={mutation.error} cancel={() => { if (guard.confirmDiscard()) cancel(); }} label={item ? 'Save changes' : 'Create item'} />
  </form>;
}
