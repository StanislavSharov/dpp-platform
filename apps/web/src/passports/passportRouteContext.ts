import { useOutletContext } from 'react-router';
import type { Product } from '../catalog/catalogTypes';
import type { Passport } from './passportTypes';

export type PassportContext = { passport: Passport; product: Product };
export function usePassportContext() { return useOutletContext<PassportContext>(); }
