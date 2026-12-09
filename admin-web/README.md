# Mini Shop Admin Web Dashboard

Responsive web-based administration panel connected directly to the Mini Shop Firebase Authentication & Cloud Firestore backend (`gen-lang-client-0868578748` / database `ai-studio-android-minishop-90327d62-cb70-413e-92fd-45c30a4682de`).

## Included Capabilities

- **Overview & Charts**: Total/active/inactive users, total shops, recent registrations, unresolved complaints, average resolution time, and Chart.js visualizations for registration trends, shop growth, city distribution, and category distribution.
- **User & Shop Management**: Search by name, shop, city, or email; filter by registration date range, city, shop type, and status; inspect user profiles, associated shops, and submitted complaints; activate/deactivate accounts; export filtered lists to CSV or Excel (`.xls`).
- **Real-Time Complaint Inbox**: Live Firestore listener with unresolved notifications, priority & status workflows (`SUBMITTED`, `UNDER_REVIEW`, `AWAITING_USER_RESPONSE`, `RESOLVED`, `CLOSED`), screenshot previews, and real-time threaded responses.
- **Multilingual Measurement Units**: Create, edit, and seed English, Amharic, and Afaan Oromo unit definitions.
- **Shop Categories**: Add, toggle, and seed selectable shop types.
- **Contact & Social Media**: Configure official email, support phone, website, Telegram, Facebook, TikTok, X, Instagram, and YouTube channels displayed in the Android app.
- **Reports, Audit Logs & Settings**: Platform summary CSV export, immutable admin audit logs, and persisted Light/Dark theme switching.

## Running Locally or Deploying

- **Local preview**: Serve `/admin-web` over any static HTTP server (for example `npx serve admin-web` or `python3 -m http.server 8080 -d admin-web`). Ensure `localhost` is listed in Firebase Auth Authorized Domains if testing Google Sign-In locally.
- **Firebase Hosting deploy**: From `admin-web/`, run `firebase deploy --only hosting --config firebase.hosting.json`.
