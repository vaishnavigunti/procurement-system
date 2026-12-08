# Procurement frontend

React + Vite single-page app for the Enterprise Procurement System backend.

## Run

1. Start the Spring Boot backend (http://localhost:8080).
2. In this folder:

       npm install
       npm run dev

3. Open http://localhost:5173 and sign in (sample users all use the password `Password@123`).

The backend address is read from `VITE_API_URL` (default `http://localhost:8080`). Copy `.env.example` to `.env`
to change it. The dev server must stay on port 5173, because the backend's CORS setting allows that origin.

## Structure

- `src/api.js` - every call to the backend (token, errors, file downloads)
- `src/auth.jsx` - login state and the logged-in user
- `src/components/Layout.jsx` - sidebar menu and top bar (add new pages to the `MENU` list)
- `src/components/Chatbot.jsx` - the procurement assistant window
- `src/pages/` - one file per screen
