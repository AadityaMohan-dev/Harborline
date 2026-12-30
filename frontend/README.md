# Trucking Operations Frontend

Responsive React + TypeScript operations workspace for container visibility and dispatcher-approved assignment. The UI reads all summary, container, status-freshness, detail, and recommendation data from the backend; it does not display placeholder operational data when the API is unavailable.

## Requirements

- Node.js 20+
- The backend running on `http://localhost:8080`

## Commands

```sh
npm install
npm run dev
```

Vite serves the frontend on its local development URL and proxies same-origin `/api/v1` requests to `http://localhost:8080`.

```sh
npm test
npm run build
```

## Dispatch flow

Choose a pickup-ready container, review ranked truck/driver recommendations and their reasons, select an option, and explicitly confirm the assignment. Choosing any recommendation below the backend-ranked top match requires a non-blank override reason. Assignment is sent only after the dispatcher checks the approval box and confirms.
