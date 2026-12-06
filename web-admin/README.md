# MiniTV Web Admin Panel & App Backend

The Web Admin Panel signs in Admins via **Google Sign-In (Firebase Auth)** (`firebase7248@gmail.com` or `maheshambaliya72@gmail.com`) and serves the REST API for the Android app (`Mini Tv`).

## Why `10.0.2.2:8080` Fails on a Real Phone
`10.0.2.2` only works inside an **Android Emulator** to reach your PC's `localhost`.
On a **real physical phone** (4G/5G or Wi-Fi), you must connect the app to either:
1. A **publicly hosted Web Admin URL** (e.g. Render, Railway, Cloud Run, or VPS: `https://your-panel.onrender.com`), **OR**
2. Your **PC's Wi-Fi LAN IP** (`http://192.168.x.x:8080`) while both your PC and phone are on the same Wi-Fi.

## Option A: Run Locally on Your PC (Same Wi-Fi)
Requires Node.js 18+ (no `npm install` needed):
```bash
node web-admin/server.js
```
The terminal prints both:
- Browser Admin URL: `http://localhost:8080`
- Phone App URL: `http://192.168.x.x:8080` (also shown with a **Copy URL** button inside TV Dashboard)

In the Android app Sign-In screen, tap **Set Web Admin Server URL** (or **Server • Tap to configure**), enter `http://192.168.x.x:8080`, and tap **Test & Save**.

## Option B: Host in the Cloud (Works on 5G Mobile Data Anywhere)
1. Deploy the `web-admin/` folder using the included `render.yaml` / `web-admin/Dockerfile` (e.g., Render, Railway, Fly.io, or Cloud Run).
2. Add your deployed domain (e.g. `your-panel.onrender.com`) under **Firebase Console → Authentication → Settings → Authorized domains** for project `gen-lang-client-0964870841` so Admin Google Sign-In works on your live URL.
3. Either set `<string name="admin_server_url">https://your-panel.onrender.com</string>` in `app/src/main/res/values/strings.xml` before building, or tap **Set Web Admin Server URL** inside the app and tap **Test & Save**.

## App User Sign-In (Custom User ID & Password)
- Default seeded credential: User ID `MRAHIR`, Password `MRAHIR7250` (editable/manageable under **App Credentials** in the Web Admin Panel).
- On Sign-In, the user's **Name**, **User ID**, **Phone Name**, **Device ID**, and **IP Address** appear immediately in **TV Dashboard** and **Users & Devices**.
