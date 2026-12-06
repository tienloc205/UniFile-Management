export { authStorage } from './httpClient';
export { authService } from './authService';
export { providerService } from './providerService';
export { fileService } from './fileService';

import { authService } from './authService';
import { providerService } from './providerService';
import { fileService } from './fileService';

export const api = {
  ...authService,
  ...providerService,
  ...fileService,
};
