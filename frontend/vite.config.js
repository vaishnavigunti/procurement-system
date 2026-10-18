import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// The backend only allows the origins http://localhost:5173 and http://localhost:3000 (see SecurityConfig),
// so keep the port fixed.
export default defineConfig({
  plugins: [react()],
  server: { port: 5173, strictPort: true },
});
