# Store listing assets

Text for the Google Play listing, ready to paste into **Play Console → Grow → Store presence → Main store
listing** (and the translated listings for Hindi and Marathi).

```
store/listing/
  en-US/  hi-IN/  mr-IN/
    title.txt              ≤ 30 characters
    short_description.txt  ≤ 80 characters
    full_description.txt   ≤ 4000 characters
    release_notes.txt      ≤ 500 characters   (What's new)
```

All files are within Play's limits (checked when they were written). Keep the claims in them true: the
listing says what the app does in this version, e.g. cloud backup is **Google Drive only** (OneDrive sign-in is
not finished, see `ROADMAP.md`).

## Graphics and what is still needed from you

| Item | Spec | Note |
|---|---|---|
| App icon | 512 × 512 PNG | Ready: `graphics/icon-512.png` |
| Feature graphic | 1024 × 500 PNG | Ready: `graphics/feature-1024x500.png` |
| Phone screenshots | 1080 × 1920 PNG | Ready: `graphics/phone-1.png` to `phone-6.png` (English) |
| Privacy policy URL | Public HTTPS page | Host `docs/PRIVACY.md` (fill in the developer name and support email first) |
| Data safety form | In Play Console | See `PLAY_STORE_PUBLISHING_GUIDE.md`, part 4.3 |
| Release signing key | Upload key / Play App Signing | See the guide, part 3; credentials go in `keystore.properties`, never in git |

## Translating a new listing

Copy `listing/en-US` to a new folder named after the Play locale, translate the four files, and keep to the
limits above.
