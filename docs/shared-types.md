# 2.06 Identify Shared Types

**Owner:** Lead Developer  
**Points:** 3  
**Priority:** Must

## Description

The QueueLess Clinic Management System uses the existing `User` class as its base class to identify and organize shared information and behaviors among different user types.

The `User` class contains common attributes such as ID, full name, username, email, mobile number, password hash, and user role. It also provides shared methods for retrieving user information, matching login identities, and validating required inputs.

## Inheritance Structure

| Base Class | Subclass |
|---|---|
| User | Patient |
| User | ClinicStaff |
| ClinicStaff | Doctor |

## Shared Attributes and Behaviors

**Shared Attributes:**
- ID
- Full name
- Username
- Email
- Mobile number
- Password hash
- User role

**Shared Behaviors:**
- Getters for user information
- Login identity matching
- Required input validation

## Implementation

The `Patient` and `ClinicStaff` classes inherit from `User`. The `Doctor` class inherits from `ClinicStaff`.

Each subclass maintains its own specific attributes and responsibilities. Patient-related information remains in `Patient`, while staff-related and doctor-related information remains in their respective classes.

The `User` base class does not depend on any specific subclass.

## Result

The existing inheritance structure allows the system to reuse common attributes and behaviors, reduce code duplication, and improve maintainability. The acceptance criteria for identifying shared types are satisfied by the existing implementation.
