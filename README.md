# La-Panchina
The problem we are looking to solve with this project is that "La Panchina" doesn't have a website. This problem persists as the owners don't invest in a website. It's an educational project aimed to give experience for every team member and make business easier and more organized, also help the restaurant reach more people. The customers and administration of the restaurant are the target audience of this project. As of today the project has 5 major features: role based authentication/authorization based on if the login os from a customer or an administrator, review system where users can directly leave a review from the website, reservation management system where customers may book a table and see the availability of the restaurant and a notification system to alert customers of they're booking status through e-mail or SMS. The goal of this project is to help the user gather information while allowing customer-restaurant interactions via online deliveries and table bookings

The systems we will use and plan on improving them (we are using: https://stockandsupplyvancouver.com as a reference because "La Panchina" doesn't have a website) are: role based-authentication and authorization, sytem-website reviews and google reviews, reservation management system, menu management system and a notification system. We will use the Google Maps Embed API.

# Iteration 1 Summary & Overview
For Iteration 1, we successfully developed and deployed the Minimum Viable Product (MVP) of the La Panchina trattoria web platform. Built using Java 21, Spring Boot 4, Thymeleaf, Spring Data JPA, and PostgreSQL hosted on Render, the system establishes a secure foundation connecting customer-facing dining features with administrative operations.

# Summary of Iteration 1 features
- Authentication & Role-Based Access Control (Epic 1):
  - Secure customer registration with phone validation and automatic CUSTOMER role assignment.
  - BCrypt password hashing (zero plain-text storage).
  - State-managed login with role-based routing (/admin for managers, / for customers).
  - Session termination (/logout) with HTTP Cache-Control headers preventing back-button exploits.
  - Administrator Dashboard displaying registered users with direct navigation cards to management page.
- Table Reservations (Epic 2):
  - Interactive reservation form with date, time, party size, and customer details.
  - Business rules validation: rejection of past dates, rejection of Mondays (restaurant closed), and operating hours enforcement (1-hour cutoff before closing).
  - Administrator Booking Management table (/admin/bookings) displaying incoming reservations.
- Dynamic Menu Management (Epic 3):
  - Public categorized menu displaying dishes, descriptions, and prices across Breakfast and Dinner menus.
  - Administrator Menu Management portal (/admin/menu) enabling full CRUD operations (adding, updating, and deleting dishes).
  - Preventing negative pricing or missing categories.
- Customer Reviews System (Epic 4):
  - Public dining reviews display with star ratings and timestamps.
  - Verified customer review submission restricted to authenticated diners.
  - Each customer can submit exactly one review, with full editing capabilities for updates.
  - Administrator review moderation portal (/admin/reviews) with confirmation for deleting inappropriate reviews.

# Iteration 2 Summary & Overview
For Iteration 2, we transitioned the La Panchina trattoria platform from an initial MVP into an integrated dining management system. Building upon our established stack—Java 21, Spring Boot 4, Thymeleaf, Spring Data JPA, Bean Validation, and PostgreSQL on Render—Iteration 2 focused on external API integrations, self-service customer operations, and automated notification workflows.

All features developed in this iteration were integrated onto dedicated feature branches, verified with automated unit and integration tests, and deployed to our live cloud environment on Render. Our automated test suite expanded from 97 tests in Iteration 1 to 224 passing automated tests in Iteration 2, maintaining 100% build with zero test failures.

# Iteration 3 Summary & Overview
For Iteration 3, we improved the La Panchina trattoria platform for a better user experience for the customers, admins and fixing the Epic 5 notification flaws (API key was pasted wrongly inside Render).

Key Iteration 3 Features Across Epics:
- For Epic 1, we added customer self-deletion (/profile/deactive) support both password and Google accounts, enforced a 12+ character password validation, tracked current and previous login, 15 mins account lock after 5 consecutive failed login attempts, and added admin account suspension table on /admin.
- For Epic 2, we implemented hourly seat capacity limits with a live seat availability on /reservation, blocked time slots that are on going for same day bookings, and added admin-side weekly closures and closed dates.
- For Epic 4, we added review reaction and popularity enhancements
- For Epic 5, we resolved the Render SendGrid config issue so real emails now deliver reliably in production and implemented the SMS notification, but because of the free plan, we weren’t able to send real SMS, and the SMS notifications run in log mode in production. 
- For Epic 6 (Newly added and in charged by Jorge Franco Tarasco), we added an admin announcement portal /admin/announcements with model validation and the live announcement displayed on the homepage for customers.

All features developed in this iteration were integrated onto the main branch, verified with automated unit and integration tests, and deployed to our live cloud environment on Render. Our automated test suite expanded from 224 tests in Iteration 2 to 366 passing automated tests in Iteration 3, maintaining 100% build with zero test failures.

# Known Issues 
## SMS Notification System (Caused by API free plan limitation)
The SMS notification logic for Epic 5, Iteration 3 is fully implemented and covered by automated tests (27 tests across the SMS notification classes). The system builds each text message, detects new bookings, status changes and upcoming reservations, chooses the channel to the customer’s contact preference, and records the result of every attempt in the notifications table.

However, we were not able to get real SMS delivery working in the deployed Render environment (so the customer doesn’t get the text message, but the administrator still gets the email). Twilio’s free trial only allows messages that use its own pre-defined templates, so it rejects the custom texts that our application sends (booking number, date, time, and party size). For this reason, SMS notifications run in log mode in production: the full text of each message is written in the application log and the notification is saved in the notifications table, but no text reaches the customer’s phone. Also to mention that Twilio’s Free Trial only allows sending text messages to verified numbers (setted inside Twilio’s account), so no other phone numbers, apart from those who are verified, are allowed in production. 

The real sender (TwilioSmsSender) is already implemented and tested against a fake server. Real delivery only requires upgrading the Twilio account and setting notifications.sms.provider=twilio with the account credentials. No other code changes are needed.
