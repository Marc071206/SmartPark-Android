# SmartPark

A smart parking app for Android, built with Kotlin and Jetpack Compose.

Group assignment

## Features

- Parking discovery, with an "AI Recommended" sort: Claude (via a Supabase Edge Function) ranks lots by estimated fee, distance, slot availability and the user's parking history, and explains each pick. Falls back to a weighted score if the AI is unavailable
- Reservation and queue management
- Parking session tracking
- Tariff management: monthly passes, payment methods, public holiday calendar
- Admin panel for managing payment methods and public holidays

## Tech Stack

- Kotlin, Jetpack Compose, Navigation Compose
- MVVM (ViewModels, repositories)
- Supabase (Postgrest, Storage) as backend
- DataStore, WorkManager, Play Services Location
- Coil for image loading

## Setup

1. Clone the repository and open it in Android Studio.
2. In your Supabase SQL editor, run `supabase/schema.sql`, then `supabase/migration_add_payment_and_holiday_management.sql`.
3. Add your Supabase URL and anon key in `data/remote/SupabaseClient.kt`.
4. Deploy the AI recommendation function (needs the [Supabase CLI](https://supabase.com/docs/guides/cli) and an Anthropic API key):
   ```bash
   supabase secrets set ANTHROPIC_API_KEY=<your key>
   supabase functions deploy ai-recommend
   ```
   Without it the app still works, using the weighted-score fallback.
5. Sync Gradle, then run on an emulator or device.



## My Contribution
Developed parking-zone management, user authentication, admin functions, and cloud database integration.
