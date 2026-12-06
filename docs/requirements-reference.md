# QueueLess Clinic Management System — Requirements

## 1. Purpose
A web-based patient registration, appointment scheduling, and clinic queue management system for the Rural Health Unit of Bulan. It reduces physical waiting, improves queue visibility, and gives clinic personnel a centralized workflow.

## 2. Users and access
- **Visitor:** view Home, About Us, Services, and Contact; create an account or log in.
- **Patient:** sign up, log in, complete patient registration, book an appointment, view queue status, cancel an eligible appointment, view profile and appointment history, and log out.
- **Clinic staff / doctor:** sign up or log in using the staff role; view dashboard, manage queues and appointments, add walk-ins, update patient statuses, inspect patient records, and log out.

## 3. Public pages
- Home: “Your Health, Our Priority. To Give People the Opportunity for a Healthy Tomorrow.”
- About Us: clinic overview, vision, and mission.
- Services: General Consultations, Dental Services, Pediatrics, Maternal Services, and Laboratory Services.
- Contact: Granado Street, Barangay Obrero, Bulan, 4706 Sorsogon, Philippines; +63 (056) 697-1991; +63 998-489-9146; payoyotrell@yahoo.com; bilazonr@yahoo.com; RHU-Bulan Facebook Page announcements.

## 4. Authentication
- Account fields: full name, username, email, mobile number, password, and confirm password.
- Login role choices: Patient or Staff; identity may be email, username, or mobile number.
- Password reset uses a verification code. The local prototype displays a demo code in the interface; production deployment must deliver it through a verified email/SMS provider.
- Authenticated navigation hides Log In and Sign In. A session-aware Dashboard and Log out control are shown instead.
- Passwords are SHA-256 hashed in this prototype. Production should use a dedicated password hashing algorithm such as Argon2id or bcrypt, HTTPS, CSRF protection, and hardened session storage.

## 5. Patient module
- Registration fields: full name (from account), age, mobile number (from account), sex, and category: Regular Patient, Pregnant, Senior Citizen, PWD, or Legal Guardian.
- Appointment fields: service, date, and time.
- Clinic appointment schedule: Monday–Friday, 8:00 AM–5:00 PM. Lunch break is 11:00 AM–1:00 PM. One-hour start slots are 8 AM, 9 AM, 10 AM, 1 PM, 2 PM, 3 PM, and 4 PM. Weekend, lunch-break, and out-of-hours bookings are rejected.
- A slot cannot be double-booked while its existing appointment is active. Cancelled and No-Show slots may be released for reassignment.
- Patient can see service, date, time, queue number, position estimate, waiting estimate, and status; refresh and cancel an eligible waiting appointment.
- Profile includes full name, mobile number, email, category, age, sex, and appointment history.

## 6. Staff / doctor module
- Dashboard: total registered patients, today's appointments, in-queue count, completed today, queue status counts (No-Show, Cancelled, Completed, Checking, Waiting, Re-Assigned), and recent activity.
- Queue Management: search, add walk-in patient, Call Next, status actions, patient detail view.
- Status flow: Waiting → Checking → Completed. Waiting can also become No-Show. A patient may cancel a Waiting appointment.
- **Reassignment restriction:** Re-Assign is permitted only when the original appointment is Cancelled or No-Show. The system creates a new walk-in appointment and queue record for the walk-in patient. Waiting, Checking, and Completed records cannot be reassigned. The original record is retained and marked Re-Assigned after its released slot is used.
- Appointments: Upcoming, Completed, Cancelled, Re-Assigned, and No-Show summaries; date/time, service, doctor, status, and view.
- Patients: searchable patient list and patient appointment history.

## 7. Non-functional requirements
- Responsive, accessible, easy-to-use interface.
- Java backend; HTML, CSS, and JavaScript frontend.
- Local JSON persistence under `data/`; compiled Java classes under `out/`.
- Local startup through `run.bat` and shutdown through `stop.bat`.
- The prototype runs on `http://localhost:8080` and requires JDK 17 or newer.

## 8. Prototype limitations / production work
- Data is stored in a local JSON file, not a multi-user database. Back up `data/store.json`.
- The server uses an in-memory session map; restarting the server logs users out.
- Demo password reset codes are shown in the UI and are not delivered by SMS/email.
- Queue wait estimates are indicative, not a guaranteed clinical wait time. Staff should verify real clinic workflow and priority policies.
- Before real patient use, add database transactions, role provisioning/approval for staff accounts, secure password hashing, HTTPS, CSRF protection, audit logs, consent/privacy notices, backups, and compliance review under applicable Philippine privacy and health-data requirements.
