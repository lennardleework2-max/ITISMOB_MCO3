# Trash to Treasure: ITISMOB MCO3 (Final Application)

**Group members:** Chua, Francheska Maxine · Tiburcio, Anne Beatrice · Lee, Lennard Cayden · Sarmiento, Arcie Paula Marie

An Android app (Kotlin + XML) for giving e-waste and fast-fashion items a second life through recycling, resale, donation and upcycling, with home pickup and eco-points rewards.

## How to run
1. Android Studio → **File › Open** → select this folder.
2. Put **`google-services.json`** in the `app/` folder (ask Lennard for it if it isn't in the repo). Without it the app won't build.
3. **File › Sync Project with Gradle Files**.
4. Run the **app** configuration on an emulator or phone (Android 7.0 / API 24+).

## Backend: Firebase (project `TrashToTreasureMCO`, Spark/free plan)
- **Authentication:** Email/Password.
- **Cloud Firestore:** location `asia-southeast1`. Security rules are in [`firestore.rules`](firestore.rules); paste them into Firestore › Rules › Publish.
- Firebase Storage needs the paid Blaze plan, so it isn't used yet.

### Firestore collections
| Collection | Fields | Owner |
|---|---|---|
| `users/{uid}` | uid, username, email, points, referralCode, referredBy, address, createdAt | Part 1 |
| `users/{uid}/pointsLog/{id}` | amount (+ earned / − spent), reason, refId, balanceAfter, createdAt | Part 1 |
| `users/{uid}/redemptions/{id}` | rewardId, rewardName, cost, code, createdAt | Part 1 |
| `referralCodes/{CODE}` | uid | Part 1 |
| `referrals/{newUid}` | referrerUid, newUid, claimed, createdAt, claimedAt | Part 1 |
| `rewards/{id}` | name, detail, cost, icon, order (seeded by the app the first time Rewards opens) | Part 1 |
| `submissions/{id}` | **userId**, **stage** (0–4), **status** ("Cancelled" when cancelled), **co2**, … | Part 3 |
| `listings/{id}` | name, price (whole pesos), condition, location, category, seller, rating, sales, imageUrl, description, featured | Part 4 |
| `orders/{id}` | userId, address, shippingMethod, paymentMethod, paymentStatus, status, items, subtotal, shippingFee, total, createdAt | Part 4 |
| `guides/{id}` | title, category, minutes, body, optional videoUrl, featured, order | Part 4 |
| `guides/{id}/comments/{commentId}` | userId, username, text, createdAt | Part 4 |
| `supportTickets/{id}` | userId, message, status, createdAt | Part 4 |

Home and Profile totals read `submissions` where `userId` = the logged-in user: `stage` 4 = completed, `co2` = kg saved.

### Seed the marketplace and Learn catalogs

Run these commands from the project folder. Use the Firebase **project ID** from Project settings and a Google Cloud account that can create documents in the project's default Firestore database.

```powershell
gcloud auth login
python tools/seed_catalog.py YOUR_PROJECT_ID --dry-run
python tools/seed_catalog.py YOUR_PROJECT_ID
```

The script skips existing document IDs and can run before or after publishing `firestore.rules`. The app loads these catalogs from Firestore. Update catalog content in the Firebase console. The support team can review tickets in the `supportTickets` collection.

Catalog photos are representative demo images from [DummyJSON](https://dummyjson.com/docs/products). The [upcycled tote photo](https://commons.wikimedia.org/wiki/File:Upcycled_Tote_Bag_(28748428697).jpg) is by Delta News Hub under [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/).

## For Parts 2–4: using Part 1's code
```kotlin
// Who is logged in?
val uid = UserRepository.currentUid ?: return

// Give or remove eco-points (always use this, never edit "points" directly)
PointsRepository.addPoints(uid, 80, PointsRules.REASON_SUBMISSION, submissionId)
PointsRepository.addPoints(uid, 20, PointsRules.REASON_PURCHASE, orderId) { error ->
    if (error != null) toast(error)
}

// Live user data (name, points, address...)
val listener = UserRepository.listenToCurrentUser { user -> /* user?.username */ }
// ...and in onDestroy / onDestroyView:
listener?.remove()
```

## Unit tests
`app/src/test/.../AppLogicTest.kt` tests validation, referral and voucher codes, the monthly chart and the eco-impact totals. Run it with right-click › **Run 'AppLogicTest'**.

## Adviser feedback applied
- **Shipping/courier:** no Lalamove or GrabExpress integration. The user picks a date and time slot, and a generic "pickup team" collects the item.
- **Eco-points:** simulated only. Redeeming deducts points and shows a demo voucher code. Nothing connects to GCash or any other pay channel.

## Project structure
```
app/src/main/java/com/trashtotreasure/app/
  *Activity.kt        one per screen
  fragment/           Home, Shop, Activity, Profile tabs
  adapter/Adapters.kt RecyclerView adapters
  data/               Firebase repositories (UserRepository, PointsRepository, ...),
                      AppLogic.kt (testable rules), DummyData.kt (being replaced by Firestore)
app/src/main/res/layout/   all XML layouts
firestore.rules            Firestore security rules
```

## Video
Put the demo recording in `video/`. In the Android Emulator, use **⋮ › Record and Playback**, or run `adb shell screenrecord /sdcard/demo.mp4`.
