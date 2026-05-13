# MedSlots — Member 3: Doctor Dashboard, Analytics & UI Design

## Role: Doctor Experience & Design Developer

---

## 1. Overview of My Contribution

I was responsible for building the entire **doctor-facing side** of the MedSlots application, including the doctor dashboard with appointment management, real-time monthly analytics, patient history tracking, and the doctor profile editor with the date-wise availability picker. I also designed and implemented the app's global UI theming — the color system, typography, Material Design components, reusable drawable shapes, and gesture-based interaction patterns that give the app its polished, professional feel.

---

## 2. Files I Worked On

### 2.1 Doctor Home — `DoctorHomeFragment.kt`

This is the primary screen a doctor sees after logging in. It serves as the **command center** for managing appointments and tracking monthly performance.

**Monthly Patient Analytics Card:**
I implemented a statistics aggregation system that provides doctors with a snapshot of their current month's performance. When the fragment loads, it runs `loadMonthlyStats()` which:
1. Queries the `appointments` collection for all appointments matching the logged-in doctor
2. Filters appointments to the **current month** by parsing the `date` field and comparing with `Calendar.getInstance()`
3. Counts **unique patients** by collecting distinct `patientEmail` values into a `HashSet`
4. Categorizes appointments by status: `"Booked"` = pending, `"Done"` = completed
5. Updates 4 stat boxes in the UI: Patients | Appointments | Completed | Pending

```kotlin
// How monthly stats are calculated
val currentMonth = Calendar.getInstance().get(Calendar.MONTH)
val currentYear = Calendar.getInstance().get(Calendar.YEAR)

for (doc in snapshot.documents) {
    val dateStr = doc.getString("date") ?: continue
    val date = SimpleDateFormat("yyyy-MM-dd").parse(dateStr) ?: continue
    val cal = Calendar.getInstance().apply { time = date }
    
    if (cal.get(Calendar.MONTH) == currentMonth && cal.get(Calendar.YEAR) == currentYear) {
        totalAppointments++
        uniquePatients.add(doc.getString("patientEmail") ?: "")
        if (doc.getString("Status") == "Done") completedCount++ else pendingCount++
    }
}
```

**Appointment List:**
Appointments are displayed in a `RecyclerView` using the `AppointmentAdapter`, grouped by date. The fragment fetches appointments for the next 3 days and organizes them with date headers (e.g., "Mon, Apr 28"). Each card shows the patient's email, time slot, clinic name, and a "Done" checkbox.

**Swipe-to-Dismiss Gesture:**
I implemented `ItemTouchHelper` with `SimpleCallback` to allow doctors to swipe an appointment card left or right to mark it as "Done". When swiped:
1. The appointment is removed from the list with a smooth animation
2. `FirestoreService.markAppointmentDone()` updates the Firestore status to `"Done"`
3. A completion record is created in the `Records` collection via `FirestoreService.addRecord()`
4. The monthly stats card refreshes automatically to reflect the change
5. A `Snackbar` confirms the action

**Swipe-to-Refresh:**
I wrapped the entire content in a `SwipeRefreshLayout` so doctors can pull down from the top to reload all data — both the stats card and the appointment list refresh simultaneously.

**Refresh Button:**
A manual refresh button in the toolbar triggers the same reload functionality for accessibility.

**Bottom Sheet Detail View:**
When a doctor taps (not swipes) an appointment card, a `BottomSheetDialog` slides up from the bottom displaying the full appointment details — patient email, phone number, selected time slot, clinic name, date, and current status. This uses the `bottom_sheet_appointment_details.xml` layout.

---

### 2.2 Doctor Profile — `DoctorProfileFragment.kt`

This fragment allows doctors to view and edit their professional information, and most importantly, manage their **date-wise availability schedule**.

**Profile Loading:**
When the fragment opens, it fetches the doctor's profile from Firestore using their Firebase Auth UID. The data populates all text fields: name, specialization, qualification, experience years, clinic name, and location.

**Date-Wise Availability Picker:**
This is the most complex UI flow I implemented. The profile shows 3 availability slots for the next 3 days. Each slot displays the actual date (e.g., "Mon, Apr 28: 9:00 AM - 1:00 PM") or "Not Set" if no availability exists.

When the doctor taps an availability slot, a **3-step picker chain** is triggered:
1. **Step 1 — DatePickerDialog:** Allows the doctor to select any future date (defaults to the expected date but can pick any)
2. **Step 2 — TimePickerDialog (Start Time):** "Select start time" — the doctor picks when their availability begins
3. **Step 3 — TimePickerDialog (End Time):** "Select end time" — the doctor picks when their availability ends

The result is formatted as `"9:00 AM - 1:00 PM"` and stored in the doctor's `availability` map under the selected date key. The update is then pushed to Firestore using `FirestoreService.updateDoctorField("availability", updatedMap)`.

```kotlin
// Availability picker flow
DatePickerDialog → user picks date → "2026-04-28"
  → TimePickerDialog → user picks start → "9:00 AM"
    → TimePickerDialog → user picks end → "1:00 PM"
      → Save: availability["2026-04-28"] = "9:00 AM - 1:00 PM"
      → Update Firestore
      → Refresh UI
```

**Booking Toggle:**
A switch control lets doctors enable or disable appointment booking. When toggled off, the doctor's card on the patient dashboard shows a red "Unavailable" dot instead of the green "Available" dot. This is saved as the `booking_enabled` field in Firestore.

**Profile Editing:**
Doctors can edit their specialization, qualification, years of experience, clinic name, and location. Changes are saved to Firestore as a batch update using `FirestoreService.updateDoctorFields()`.

**Logout:**
The logout button clears the Firebase Auth session, wipes SharedPreferences, and navigates back to the `WelcomeActivity` with `finishAffinity()` to clear the activity back stack.

---

### 2.3 Doctor History — `DoctorHistoryFragment.kt`

This fragment shows the doctor's complete record of patients they have treated — essentially a medical history log.

**Data Source:**
Queries the `Records` collection in Firestore, filtering by the doctor's name or email. Results are sorted by date in descending order (most recent first).

**Search:**
I implemented a `SearchView` that filters records in real-time by:
- Patient name
- Patient contact number
- Diagnosis or record type

The search uses case-insensitive `contains()` matching and updates the RecyclerView as the user types.

**Record Count:**
A text view at the top shows the total number of patient records (e.g., "12 records found"), updating dynamically as the search filter is applied.

**Adapter:** Uses `PatientHistoryAdapter` to bind record data to list items.

---

### 2.4 Doctor Dashboard Container — `DoctorDashboardActivity.kt`

This is the host activity for all 3 doctor fragments. It implements a `BottomNavigationView` with 3 tabs:
- **Home** (appointment management + stats)
- **History** (patient records)
- **Profile** (settings + availability)

Fragment switching is handled using `supportFragmentManager` transactions with `replace()`. The `bottomNav.setOnItemSelectedListener` routes navigation events to the correct fragment.

---

### 2.5 Adapters I Built

#### `AppointmentAdapter.kt`
Binds upcoming appointments to the doctor home screen. Each card displays:
- Date header (e.g., "Mon, Apr 28") — shown once per date group
- Patient email/name
- Time slot (e.g., "9:00 AM - 9:15 AM")
- Clinic name
- A "Done" checkbox that triggers `markAppointmentDone()` when tapped
- Ripple touch effect for interactive feedback

The adapter supports an `onMarkDone` callback that the fragment uses to update the backend when the checkbox is toggled.

#### `AppointmentHistoryAdapter.kt`
Displays appointment history cards for the patient's history screen. Shows:
- Date section headers for grouping
- Doctor name, clinic, specialization, location
- Time slot and booking date
- Color-coded status badge (Blue = "Booked", Green = "Done")
- Share button for WhatsApp sharing

#### `PatientHistoryAdapter.kt`
Simple adapter for the doctor's history fragment. Displays patient records with:
- Patient name and contact number
- Visit date formatted using `SimpleDateFormat`
- Diagnosis or treatment notes

---

### 2.6 Global UI & Theming (`res/`)

#### `colors.xml` — Color System
I designed the complete color palette for the application using Material Design color guidelines:

**Primary Palette (Teal):**
- `teal_primary` (#009688) — main brand color
- `teal_dark` (#00796B) — status bar, pressed states
- `teal_light` (#80CBC4) — backgrounds, highlights
- Full teal scale from `teal_50` to `teal_900` for nuanced UI

**Neutral Palette (Grey):**
- `grey_50` through `grey_700` for backgrounds, text, dividers

**Status Colors:**
- `status_green` / `status_green_light` — available, completed
- `status_red` / `status_red_light` — unavailable, error
- `status_orange` — warnings
- `status_blue` / `status_blue_light` — booked, info

**Gradients:**
- `gradient_start` (teal) + `gradient_end` (blue) — used in header backgrounds

#### `themes.xml` — App Themes
Defined two themes:
1. `Theme.MedSlots` — main app theme with teal primary/secondary colors, Material 3 components
2. `Theme.MedSlots.NoActionBar` — variant without action bar for screens with custom toolbars (map, etc.)

Both themes configure `colorPrimary`, `colorPrimaryVariant`, `colorSecondary`, `colorOnPrimary`, and `statusBarColor`.

#### `strings.xml` — All Text Content
Centralized all user-facing text strings for maintainability and potential future localization. Includes app name, button labels, navigation titles, hint texts, and error messages.

#### Drawable Shapes (Custom XML Backgrounds)

| File | Purpose | Used In |
|---|---|---|
| `rounded_card.xml` | White rounded rectangle (12dp corners) with elevation | All card layouts |
| `rounded_button_teal.xml` | Teal rounded button (24dp corners) | Login, signup, booking buttons |
| `rounded_edittext.xml` | Light grey rounded input border (8dp corners) | All text input fields |
| `search_background.xml` | White rounded search bar background | Dashboard, history search bars |
| `circle_teal.xml` | Circular teal shape | Doctor avatar backgrounds |
| `gradient_teal_blue.xml` | Teal→Blue horizontal gradient | Welcome headers, dashboard top bar |
| `gradient_teal_light.xml` | Light teal gradient | Section backgrounds |

#### Menu Definitions

| File | Purpose |
|---|---|
| `bottom_nav_doctor.xml` | Doctor bottom nav: Home, History, Profile (with Material icons) |
| `bottom_nav_patient.xml` | Patient bottom nav: Dashboard, Map, Reports, Profile |

---

### 2.7 XML Layouts I Designed

#### Fragment Layouts
| Layout | Purpose |
|---|---|
| `fragment_doctor_home.xml` | Welcome text + monthly stats card (4 stat boxes) + appointment RecyclerView |
| `fragment_doctor_history.xml` | Search bar + record count label + patient records RecyclerView |
| `fragment_doctor_profile.xml` | 3 availability slots + specialization/qualification/experience fields + booking toggle + logout |

#### Activity & Item Layouts
| Layout | Purpose |
|---|---|
| `activity_doctor_dashboard.xml` | Fragment container + bottom navigation host |
| `item_appointment.xml` | Appointment card: date header, patient info, time, "Done" checkbox |
| `item_patient_history.xml` | Record card: patient name, contact, date, diagnosis |
| `bottom_sheet_appointment_details.xml` | Full appointment details popup sheet |

---

## 3. Gesture Implementations

| Gesture | Screen | How It Works |
|---|---|---|
| **Swipe left/right to dismiss** | Doctor Home | `ItemTouchHelper.SimpleCallback` with `LEFT or RIGHT` direction. Marks appointment as "Done" in Firestore |
| **Pull down to refresh** | Doctor Home | `SwipeRefreshLayout` wrapping the content. Triggers `loadAppointments()` + `loadMonthlyStats()` |
| **Touch ripple** | All cards | `android:foreground="?attr/selectableItemBackground"` on card root layouts. Provides material ink ripple effect on touch |

---

## 4. Technical Challenges I Solved

1. **Monthly Stats Aggregation:** Parsing date strings across different formats, handling timezone issues, and counting unique patients using HashSet — all done client-side without any server-side aggregation functions.

2. **Swipe-to-Dismiss with Backend Sync:** The `ItemTouchHelper` removes the item from the adapter immediately for smooth UX, but the Firestore update happens asynchronously. I had to handle the case where the backend update might fail after the UI has already changed.

3. **Sequential Dialog Chain:** The 3-step availability picker (Date → Start Time → End Time) required chaining three separate Android dialogs. Each dialog's `onDateSet` / `onTimeSet` callback launches the next dialog in sequence, passing accumulated state.

4. **Consistent Theming:** Ensuring all screens use the same color palette, corner radii, spacing, and typography by extracting everything into `colors.xml`, `themes.xml`, and reusable drawable shapes. This prevents visual inconsistencies across the app.

5. **Fragment Lifecycle Management:** Doctor fragments are replaced (not added) in the container to prevent memory leaks. Each fragment independently manages its own Firestore listeners and cancels coroutines in `onDestroyView()`.
