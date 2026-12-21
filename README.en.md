# echo-muse

[日本語版 README](README.md)

This app turns an Echo Show 5 into a screen where **Muse (Meta's personal agent) lives**, instead of Alexa.

Say "Hey Muse" and you can just talk. What you say, and Muse's reply, appear on screen as captions.

When idle, it shows a dashboard with the clock, weather, and your schedule. The wallpaper is an illustration Muse generates for that day's weather and season — the character on the right, the clock and cards on the left.

![Dashboard illustration](docs/dashboard.svg)

## What this fork does

- **The idle screen is HTML** — Muse can rewrite what's on screen (clock, weather, schedule, wallpaper) without rebuilding the app.
- **The wallpaper stays during calls** — captions on the left, wallpaper on the right. The screen doesn't flip to something else the moment you start talking.
- **Muse looks after it in the background** — wallpaper generation, hourly schedule sync, and direct screen updates run as Muse's scheduled tasks.

In short: the app is the "voice and screen" foundation, and Muse is the one who keeps the contents fresh every day.

This is an unofficial personal project, not a Meta or Amazon product. Device modification procedures are not documented here.

## How it works

- The idle screen is a WebView shell showing `/sdcard/echo-muse/dashboard/index.html`. When the file changes, it reloads automatically.
- Paired-device commands `dashboard.html.get` / `dashboard.html.update` let Muse read and replace the on-device HTML directly — no adb push needed.
- During a call, the app calls `window.onEchoCaption({userText, museText, speaking, active, status})`. If the page doesn't define it, a default caption panel covers the left half.
- A dashboard template lives in `dashboard/index.html` (clock, weather, schedule, wallpaper). It contains no real events or wallpaper URLs.

### What Muse does on its side

- **Wallpaper generation**: Muse generates a character illustration matching the day's weather and season, and reflects it as the dashboard wallpaper. The image is downscaled to 960×480 and embedded directly in the dashboard HTML, so no public link is created. Generated images are not in this repository.
  - Composition rules (so another Muse can reproduce it):
    - Landscape 2:1 (e.g. 1920×960); the screen is 960×480
    - **Draw the character large on the right half.** The left half holds the clock, weather, schedule, and call captions, so keep it dark and uncluttered
    - The character must not spill into the left half. The bottom-left (about 22vh from the bottom) is covered by the avatar icon and buttons
    - Express the day's weather, season, and time of day through the background, clothing, and props (an umbrella when it rains, warm clothes when it snows)
    - No text, logos, or watermarks in the image
- **Schedule auto-sync (scheduled task)**: every hour, Muse checks the calendar and updates the embedded events in the dashboard HTML only when they change. Real events are not in this repository.
- **Direct dashboard updates**: layout and font tweaks are done by reading the current HTML with `dashboard.html.get`, editing it, and applying it with `dashboard.html.update`.
- **Notes**: `display.card` pins a short note on the idle screen.

Weather is fetched by the dashboard HTML directly from Open-Meteo (fixed to Tokyo's 23 wards). Secrets such as calendar URLs and tokens stay on the device and on Muse's side, never in this repository.

## Technical overview

An Android smart-display implementation that runs Meta's [muse-gadget-sdk](https://github.com/facebookincubator/muse-gadget-sdk) protocol and the "Hey Muse" wake-word engine natively on an Amazon Echo Show 5 (2nd gen / `C76N8S` / codename `cronos`, LineageOS 18.1), providing hands-free voice conversation, real-time captions, and the official avatar, Alexa-style.

For the codebase layout, build steps, pairing setup, and license, see the [Japanese README](README.md) — the technical sections there are the source of truth.
