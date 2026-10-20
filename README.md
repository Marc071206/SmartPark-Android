# SmartPark

A smart parking app for Android, built with Kotlin and Jetpack Compose.

Mobile application development course assignment, TAR UMT.
Group assignment ([N] members).

## Features

- Parking discovery, with an "AI Recommended" sort that ranks lots by a weighted score of estimated fee, distance and slot availability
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
4. Sync Gradle, then run on an emulator or device.

## Team

- [Your Name] - [your module]
- [Member 2] - [their module]

## My Contribution

- [What you built]
