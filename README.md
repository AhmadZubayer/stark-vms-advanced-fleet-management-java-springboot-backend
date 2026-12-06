# StarkVMS V2 Documentation

## 1. Links

- Frontend – https://stark-vms-frontend-flutter.vercel.app/
- Backend – https://stark-vms-springboot-backend.vercel.app/
- API documentation – https://stark-vms-springboot-backend.vercel.app/docs
- Frontend repository – https://github.com/AhmadZubayer/stark-vms-frontend-flutter
- Backend repository – https://github.com/AhmadZubayer/stark-vms-advanced-fleet-management-java-springboot-backend

## 2. Abstract

StarkVMS is a fleet management application that helps organisations manage vehicles, drivers, documents, maintenance, and live locations in one place. Fleet managers often use separate files and reminders, which can lead to missed renewals, unclear assignments, and delayed servicing. This project brings those tasks into a web interface built with Flutter and a Java Spring Boot backend. PostgreSQL stores records, private storage holds uploaded files, and OCR suggests document details for users to review. A Python simulator and Redis provide vehicle locations for tracking demonstrations. Administrators, transport officers, business owners, and drivers benefit from clearer records, expiry alerts, maintenance history, and faster access to fleet information. The system supports daily decisions while reducing repeated manual entry and avoidable administrative mistakes.

**KEYWORDS:** Tesseract OCR, Java Data JPA, Server-Sent Events (SSE), Flyway, Hibernate, Redis, Jedis, Supabase, JWT Authentication, Docker, CI/CD, Springboot, Flutter Web

## 3. Functional Requirements

FR1 - Vehicle Management: Create, edit and delete vehicles, upload photos, and manage vehicle status.

FR2 - Vehicle Search: Search, filter, sort and paginate vehicle records.

FR3 - Document Management: Manage registration, tax token, insurance, fitness and route permit documents.

FR4 - File Upload: Upload validated PDF, JPG and PNG documents up to 5 MB.

FR5 - Document Extraction: Extract fields using OCR, review suggestions, confirm details and store files privately.

FR6 - Expiry Alerts: Display alerts for expired and soon-to-expire documents.

FR7 - Document Viewing: View PDFs within the application and download documents.

FR8 - Maintenance Management: Schedule maintenance and record service details, costs, workshops, notes and history.

FR9 - Driver Management: Manage driver records, photos, availability, vehicle assignments and assignment history.

FR10 - Fleet Dashboard: Display fleet totals, maintenance statistics, document expiry and system health.

FR11 - Live Tracking: Show vehicle locations, search, refresh, speed, heading and daily tracking statistics.

FR12 - Administrator Authentication: Authenticate administrators with ten-hour default tokens and restore sessions after reload.

FR13 - Responsive Interface: Provide responsive navigation, light and dark themes, notifications and detail sidebars.

## 4. ER diagram

The following diagram shows the main business entities. Each relationship uses a plain line with 1 and N labels. A vehicle has at most one tracking configuration. Assignment rows preserve history.

![stark-vms-database-schema](docs/stark-vms-database-schema.png)

## 5. How a request travels

![Request, storage and live tracking](docs/request-flow.png)

Flutter requests pass through Spring Security, controller validation and transactional services. Repositories persist business data in Supabase PostgreSQL. Document services validate files and extract suggested fields for review. After confirmation, the Supabase storage adapter uploads private objects and the database holds their metadata. Authorized viewing returns a temporary signed URL, which the browser uses to retrieve the file from Supabase Storage.

For live tracking, Flutter opens the authenticated SSE endpoint. The first subscriber triggers tracking startup through the Python simulator. Python advances simulated route positions and writes Redis position hashes, bounded trails and daily runtime and idle statistics with expiry. The Java backend polls position and statistics hashes every five seconds while clients are subscribed. It maps tracker identifiers to PostgreSQL vehicle records and broadcasts changed snapshots as SSE positions events. Twenty-second heartbeats keep the stream active and trigger simulator keepalive calls.

Security handlers build authentication and permission failures. GlobalExceptionHandler handles controller and business exceptions. The diagram shows their separate response paths.

## 6. C4 diagrams

These views move from the system context to containers, backend components, and selected backend code dependencies. Diagrams use Roboto Mono and large labels.

### Level 1 – System context

![c4-1-context](docs/c4-1-context.png)

### Level 2 – Containers

![c4-2-containers](docs/c4-2-containers.png)

The backend also reads Redis, sends authenticated simulator commands, and persists confirmed document metadata through JPA repositories.

### Level 3 – Backend components

![c4-3-components](docs/c4-3-components.png)

### Level 4 – Document code

![c4-4-code](docs/c4-4-code.png)

The code view covers fleet CRUD, assignments, maintenance, document processing, storage and live tracking. Related classes share boxes to keep the overview readable. Storage runs after document review and confirmation.

## 7. Challenges faced

### 7a. How can we extract document text and suggest fields for review?

Upload document → Validate format, content, size and page count → PDFBox extracts digital PDF text or renders scanned pages → Tesseract reads images using English + Bengali through ProcessBuilder → Apply timeout and concurrency limits → Normalize text → Match labels, regex, keywords and dates → Return document number, vehicle registration, issue date and expiry date → Leave unclear fields empty → Flutter shows editable suggestions → User reviews and confirms → Store file and metadata → Clean up temporary files

### 7b. How can we support storage providers through adapters and strategies?

app.storage.provider setting → StorageConfig selects the provider through dependency injection (Strategy) → Services call the DocumentStorage contract → SupabaseStorageAdapter translates operations into Supabase requests, signed URLs and error handling (Adapter)

Same contract → Add another storage provider or substitute a fake implementation for tests

### 7c. How can maintenance update vehicle status while preserving an administrator's changes?

Due maintenance in Dhaka time → Lock vehicle row → Check vehicle is ACTIVE and no maintenance is IN_PROGRESS → Start maintenance → Set vehicle to MAINTENANCE → Complete or cancel → Check current status and other IN_PROGRESS records → Return to ACTIVE when eligible → Preserve an administrator’s override, such as INACTIVE

### 7d. How can we simulate vehicle locations and show live updates?

Open live map → Flutter connects through SSE → First client triggers Python startup using a shared key → asyncio moves vehicles along routes every ~60 seconds → Redis stores positions, trails and daily statistics → Spring Boot maps trackers to vehicles and checks Redis every 5 seconds → Changed positions stream to Flutter → Map and sidebar update

Clients remain connected → Keepalive every 20 seconds → All clients disconnect → Keepalives stop → Python stops after ~90 seconds → Location entries expire after 180 seconds without updates

### 7e. Major bug faced during production and how it was solved

Live tracking worked locally, but all vehicles appeared offline in production. Attempting to redeploy the simulator, correcting its port, adding backend retries, and improving Flutter reconnection helped address other issues, but tracking stayed offline until the missing simulator URL was configured. The deployed backend was missing SIMULATOR_URL, so it tried to reach the Python simulator on localhost. We added the hosted simulator URL, redeployed the backend, and verified that all five vehicles received live location updates.



### Application screenshots

#### 1. Sign in

![Sign in](screenshots/1.jpg)

#### 2. Fleet dashboard

![Fleet dashboard](screenshots/2.jpg)

#### 3. Live vehicle locations

![Live vehicle locations](screenshots/3.jpg)

#### 4. Vehicle list

![Vehicle list](screenshots/4.jpg)

#### 5. Vehicle details

![Vehicle details](screenshots/5.jpg)

#### 6. Vehicle documents

![Vehicle documents](screenshots/6.jpg)

#### 7. Vehicle maintenance history

![Vehicle maintenance history](screenshots/7.jpg)

#### 8. Assign driver

![Assign driver](screenshots/8.jpg)

#### 9. Driver list

![Driver list](screenshots/9.jpg)

#### 10. Add driver

![Add driver](screenshots/10.jpg)

#### 11. Maintenance list

![Maintenance list](screenshots/11.jpg)

#### 12. Add maintenance

![Add maintenance](screenshots/12.jpg)

#### 13. Document list

![Document list](screenshots/13.jpg)

#### 14. Autocomplete data using tesseract ocr

![Autocomplete data using tesseract ocr](screenshots/14.jpg)

#### 15. Document expiry notifications

![Document expiry notifications](screenshots/15.jpg)

#### 16. Mobile dashboard

<img src="screenshots/16.jpg" alt="Mobile dashboard" width="320">

#### 17. Mobile vehicle form

<img src="screenshots/17.jpg" alt="Mobile vehicle form" width="320">

#### 18. Dark mode dashboard

![Dark mode dashboard](screenshots/18.jpg)

## 8. Business logic & Validations

### Vehicles and identifiers

- The database generates a unique ID for each vehicle. The vehicle number must also be unique after trimming spaces and ignoring letter case.
- Changing a vehicle keeps its existing ID, document links, maintenance history and assignments.
- Vehicle status controls availability. An INACTIVE or RETIRED vehicle cannot receive a driver assignment.
- Related records can prevent deletion. The API returns a clear conflict message when linked records must be handled first.

### Drivers and assignments

- Licence numbers must be unique, ignoring letter case.
- A driver must be ACTIVE and have a current licence before assignment. Dates use Dhaka time.
- One driver can have one current vehicle, and one vehicle can have one current driver.
- The assignment picker hides drivers already assigned elsewhere. The vehicle picker offers available vehicles for a new assignment.
- The backend checks availability again when saving. Database constraints and row locks protect against two administrators assigning the same driver at once.
- Changing a vehicle's driver closes the old assignment and creates a new history entry. The assignment note and assigning account are recorded.
- Unassign a driver before assigning them elsewhere or making them INACTIVE.
- A driver with assignment history cannot be deleted. Deactivation preserves that history.

### Maintenance

- Maintenance records store the service date, type, cost, workshop and notes. Cost cannot be negative.
- New or edited scheduled maintenance cannot use a past date.
- Only SCHEDULED records can be edited. Only IN_PROGRESS records can be completed.
- Due maintenance starts when the vehicle is ACTIVE and no other maintenance is in progress.
- Starting maintenance changes the vehicle to MAINTENANCE.
- Completion or cancellation releases the vehicle only when no other maintenance is in progress and its current status is still MAINTENANCE.
- An administrator's separate status change, such as INACTIVE, is preserved.
- The scheduler and date comparisons use Asia/Dhaka so a service starts on the expected local day.

### Documents, OCR and expiry

- Supported vehicle documents include registration, tax token, insurance, fitness, route permit and other documents.
- PDF, JPG and PNG documents have a 5 MiB limit, shown as 5 MB in the interface. The multipart request limit is 6 MB.
- The backend checks file content as well as the extension. PDF page limits and OCR timeouts protect processing resources.
- Flutter checks document size before upload. Document files retain their original contents.
- PDFBox reads digital PDF text. Scanned pages and images use Tesseract with English and Bengali support.
- OCR suggests document number, vehicle registration, issue date and expiry date. Unidentified values stay empty for review.
- The user reviews and confirms suggestions before permanent submission. OCR results can be corrected.
- An expiry date cannot be earlier than its issue date.
- Past expiry dates produce expired alerts. Upcoming dates within the configured warning period produce expiring-soon alerts.
- Alerts and document summaries use saved metadata. A document without a recognised expiry date needs the user to enter one.
- Private buckets hold files, while PostgreSQL stores metadata and object keys. Authorized viewing uses temporary signed URLs.
- Version checks protect document updates from overwriting another user's changes.

### Photos and Flutter processing

- Vehicle and driver photos are resized before upload to fit within 1 MiB.
- Flutter accepts source photos up to 30 MiB, corrects orientation and limits the longest side to 2048 pixels.
- It converts the photo to JPEG, tries quality levels 88, 72 and 55, and reduces dimensions further until the result fits.
- The backend still validates uploads. Browser processing helps reduce upload time and storage use.
- Photos support zooming in the interface. PDFs open in the in-app viewer with search, zoom and download controls.

### Dates

- Date of birth < today
- Scheduled maintenance date ≥ today
- Completed maintenance date ≤ today
- Licence expiry date ≥ today for assignment
- Document expiry date ≥ issue date
- Expired document date < today
- Document issue date has no past/future restriction

### Search and list handling

- Search, filtering, sorting and pagination run on the backend, which keeps results consistent as the fleet grows.
- Only approved sort fields are accepted. Invalid sorting requests receive a clear error.
- Page sizes are capped at 100. Stable ordering makes pagination predictable.

### Live tracking and Redis

- PostgreSQL stores the durable link between a vehicle and its tracker.
- Python simulates route movement and writes latitude, longitude, speed, heading and timestamps to Redis.
- Redis suits frequently replaced positions, short trails and counters because these values need fast reads and automatic expiry.
- Keeping this temporary GPS stream in Redis avoids repeatedly inserting short-lived samples into PostgreSQL.
- Redis keeps bounded trails and daily runtime and idle totals. Expiry removes stale values and resets daily data.
- The current design stores operational tracking data with expiry. Long-term journey reporting would need durable location history.
- The first SSE subscriber starts tracking. Java polls Redis every five seconds and sends changed position snapshots to connected clients.
- Twenty-second heartbeats keep the stream active and trigger simulator keepalive calls.
- The Java-to-Python connection uses a shared simulator key. Redis credentials stay on the server.

### Access and reliability

- Protected endpoints require a valid access token and the appropriate permission. The health endpoint is public.
- New access tokens default to ten hours. Flutter restores the saved session after reload and clears it on logout or expiry.
- Documents are scoped to their owning account. Storage credentials are kept in environment settings.
- Failed requests return consistent errors. External storage and simulator failures receive controlled responses.
- Database transactions keep related changes together. External file operations use lifecycle states and cleanup handling to recover from partial failures.


## 9. UI design decisions

- Deep Blue #1F4E79 anchors navigation, headings and primary actions. Corporate Blue #5B9BD5 provides highlights.
- Charcoal #1F2937 supports readable text. Green #2E7D32 signals active or successful states, while Red #D32F2F signals errors, deletion and expired items.
- Light mode uses a #F6F6F6 page background and white cards. Dark mode uses #171815 backgrounds and #242424 cards. Soft Gray #F5F7FA supports secondary surfaces.
- The local Inter variable font keeps typography consistent. Compact fields and clear font weights support dense operational screens.
- Striped tables make fleet records easy to scan. Clicking a row opens details in a sidebar, with actions kept in a fixed footer.
- Desktop forms slide in from the right. Mobile forms open from the bottom and use most of the screen.
- Searchable dropdowns handle growing vehicle and driver lists. Related steps stay in one form to reduce repeated navigation.
- Text labels accompany status colors. Success toasts, inline validation and concise confirmations provide feedback.
- Subtle transitions help users follow navigation and panel changes. Desktop navigation stays visible, while mobile navigation moves to the bottom.

## 10. Tools, Java APIs, and Flutter packages

<table>
<thead><tr><th>Java Spring backend</th><th>Flutter Web frontend</th><th>Python FastAPI</th></tr></thead>
<tbody><tr><td>Spring Security OAuth2 Resource Server and JWT, Spring Data Redis, Spring Data JPA and Hibernate, Flyway, Apache PDFBox, ProcessBuilder, SseEmitter, RestClient, java.util.concurrent, java.time, java.util.regex</td><td>flutter_map and latlong2, pdfrx, image, file_selector_web, go_router, shared_preferences, http_parser</td><td>redis.asyncio, asyncio, contextlib.asynccontextmanager, Pydantic, secrets</td></tr></tbody>
</table>

These packages and APIs support document processing, streaming, concurrency, persistence and integrations.

## 11. Folder structure and architecture

### Backend

```text
vms-backend/
├── src/main/java/com/example/stark_vms_server/
│   ├── config/                 Security, storage and tracking configuration
│   ├── controller/             HTTP entry points grouped by feature
│   ├── dto/                    Request and response models
│   ├── entity/                 Persisted domain entities
│   ├── repository/             JPA database access
│   ├── service/                Business logic grouped by feature
│   ├── storage/                Storage contracts and Supabase adapter
│   └── exception/              Consistent failures and status handling
├── src/main/resources/
│   ├── application.properties
│   └── db/migration/           Versioned Flyway SQL
├── src/test/                   Unit and integration verification
├── docs/                       Implementation and verification notes
├── .github/workflows/          Backend CI workflow
├── Dockerfile
└── pom.xml
```

Spring MVC controllers receive requests, services apply rules, repositories load and save entities, and DTOs define API responses. Flutter provides the user interface for this REST backend. Feature folders keep related vehicle, document, maintenance, driver, and tracking code together.

### Frontend

```text
vms-frontend-flutter/
├── lib/
│   ├── main.dart
│   ├── components/
│   │   ├── layout/
│   │   ├── navbar/
│   │   └── shared/
│   ├── core/
│   │   ├── constants/
│   │   ├── models/
│   │   ├── network/
│   │   └── router/
│   ├── features/
│   │   ├── auth/
│   │   ├── drivers/
│   │   ├── live_vehicles/
│   │   └── vehicles/
│   └── theme/
├── assets/fonts/inter/
├── test/
├── web/
├── deploy/                     Nginx startup and runtime API configuration
├── Dockerfile
└── pubspec.yaml
```

The frontend uses feature-based separation with MVVM-style responsibilities. Widgets render views and handle interaction, repositories call APIs, model objects hold data, and state controllers notify views. AppSession and ThemeController are examples of state outside page rendering. Some page state remains in widgets, so MVVM is applied as a guiding separation rather than a complete ViewModel layer for every screen.

## 12. Unit and integration testing

- Backend unit tests isolate validation, field extraction, provider errors, simulator requests, and service decisions using JUnit and Mockito.
- MockMvc integration tests send HTTP requests through Spring controllers and security into repositories.
- PostgreSQL integration runs use the separate local stark_vms_test database. Flyway builds and validates its schema.
- External storage and simulator dependencies use controlled test implementations where appropriate.
- Maven Surefire runs unit tests, and Failsafe runs integration tests during verify.
- The recorded backend publication run passed 67 unit tests and 21 integration tests.
- Flutter tests use mock HTTP responses to check repository calls, upload review, assignment panels, routing, navigation, and rendering.
- The recorded frontend publication run passed 27 tests and Flutter analysis.
- A browser check confirmed that reloading a protected route restores the saved session. A real local login confirmed a 36,000-second token lifetime.
- Test reports were retained in separate run directories. These recorded results describe those runs.

## 13. CI/CD pipeline

### CI pipeline

GitHub push / pull request → Checkout repository → Set up Java 17 → Start disposable PostgreSQL → Install Tesseract English + Bengali → Run mvn verify with test database and signing key → Build Docker image → Verify OCR languages inside container

### CD pipeline

Connected Git branch updated → Vercel builds deployment → Apply environment settings for database, Redis, storage, simulator and authentication → Required checks pass → Promote to production

## 14. Use of AI

Used Antigravity and Codex for small, step-by-step guidance, implementation suggestions, debugging, and explanations. Code snippets were entered manually into IntelliJ IDEA during that workflow.
