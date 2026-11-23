# Trash to Treasure: MOBDEVE MCO Phase 2 (Interactive Prototype, UI only)

**Group members:** Chua, Francheska Maxine · Tiburcio, Anne Beatrice · Lee, Lennard Cayden · Sarmiento, Arcie Paula Marie

An Android (Kotlin + XML) prototype. Every screen is built and you can move between all of them.
All data is dummy, in-memory data (`data/DummyData.kt`). There's no backend, AI service, courier, or payment API.

## How to run
1. Android Studio → **File › Open** → select this `TrashToTreasure` folder.
2. Wait for Gradle sync (it downloads Gradle 8.7, AGP 8.5.2, and SDK 34 if they're missing).
3. Run the **app** configuration on an emulator or phone (Android 7.0 / API 24+).

## Adviser feedback applied
- **Shipping/courier:** no Lalamove or GrabExpress integration. The user picks a date and time slot, and a generic "pickup team" collects the item. Pickup is free in the prototype.
- **Eco-points:** simulated only. Redeeming deducts points locally and is labelled "simulated". Nothing connects to GCash or any other pay channel.

## Screens (20)
| Flow | Screens |
|---|---|
| Account | Welcome → Log in / Register |
| Main tabs (bottom nav) | Home · Shop · **Submit** · Activity · Profile |
| Marketplace | Search + category chips → Product detail → Cart → Checkout → Order placed |
| Submit an item (4 steps) | Photos & details → AI check (dummy results) → Choose route (Recycle / Resale / Donate / Upcycle) → Book pickup → Pickup booked |
| Tracking | Activity list (filter by status) → Item story (impact + timeline + cancel pickup) |
| Profile | Monthly points chart · Rewards (simulated redeem, referral code) · Learn → Article/Video + comments · Help (FAQ) |

Preview images of every screen are in `docs/screens/`.

## Project structure
```
app/src/main/java/com/trashtotreasure/app/
  *Activity.kt        one per screen
  fragment/           Home, Shop, Activity, Profile tabs
  adapter/Adapters.kt RecyclerView adapters (dummy data)
  data/               DummyData.kt, Draft.kt (submission in progress)
app/src/main/res/layout/   all XML layouts
```

## Video
Put the screen recording in `video/`. In the Android Emulator, use **⋮ › Record and Playback**, or run `adb shell screenrecord /sdcard/demo.mp4`.
