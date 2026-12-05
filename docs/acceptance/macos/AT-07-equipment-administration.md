# AT-07 Equipment administration

**Requirements:** FR-20, FR-21, FR-22, FR-23  
**Result:** PASS  
**Platform:** Mac OS X 26.5.1 · Java 17.0.12  
**Tester:** sanskriti (run by the acceptance test program) · **Date:** 2026-12-05

## Preconditions

- Fresh database with the demo data (24 items; accounts admin1, jsmith, mlee).
- Clock set by the test program to 2026-12-07 08:30; it moves only where a step says so.
- Pickup window 30 minutes unless a step changes it.

## Steps

| Step | Action | Expected | Actual | Result | Screenshot |
|---|---|---|---|---|---|
| 1 | Sign in as admin1 and click Equipment…. | Equipment Management lists the items. | Equipment Management: EQ-001  \|  Dell Latitude 5440  \|  Laptop  \|  GOOD  \|  Operational | PASS | [AT-07-01.png](screenshots/AT-07-01.png) |
| 2 | Click Add, enter ID EQ-100 and leave Name empty, and click OK. | An error pop-up says "Name is required." | Equipment Management: Name is required. | PASS | [AT-07-02.png](screenshots/AT-07-02.png) |
| 3 | Click OK on the error. | The Add Equipment form opens again with EQ-100 still typed, for correction. | Add Equipment: EQ-100 | PASS | [AT-07-03.png](screenshots/AT-07-03.png) |
| 4 | Fill in Name Test Tripod, Category Camera, Description Aluminium, Good, Operational; click OK. | The item is saved and listed. | Equipment Management: EQ-100  \|  Test Tripod  \|  Camera  \|  GOOD  \|  Operational | PASS | [AT-07-04.png](screenshots/AT-07-04.png) |
| 5 | Click Add again with the same ID EQ-100 and all fields filled; click OK. | "Equipment ID EQ-100 already exists." is shown. | Equipment Management: Equipment ID EQ-100 already exists. | PASS | [AT-07-05.png](screenshots/AT-07-05.png) |
| 6 | Close the error and cancel the form. Select EQ-100 and click Edit. | The Edit form opens; the ID can't be changed. | ID field shows EQ-100 and is read-only | PASS | [AT-07-06.png](screenshots/AT-07-06.png) |
| 7 | Change the name to Test Tripod Pro and click OK. | The new name is saved with the same ID. | Equipment Management: EQ-100  \|  Test Tripod Pro  \|  Camera  \|  GOOD  \|  Operational | PASS | [AT-07-07.png](screenshots/AT-07-07.png) |
| 8 | Select EQ-005 Nikon D3500 (non-operational) and click Return to Service. | A Return to Service pop-up asks to confirm it is fit for use and to choose Good or Fair. | Return to Service: Confirm Nikon D3500 is fit for use. Select its condition. | PASS | [AT-07-08.png](screenshots/AT-07-08.png) |
| 9 | Choose Good and click OK. | EQ-005 is Operational with condition Good. | Equipment Management: EQ-005  \|  Nikon D3500  \|  Camera  \|  GOOD  \|  Operational | PASS | [AT-07-09.png](screenshots/AT-07-09.png) |
| 10 | Click Close. | The catalog shows EQ-005 Operational. | Equipment Reservation System - Equipment Catalog: EQ-005 · Nikon D3500 · Camera · Good · Operational · — | PASS | [AT-07-10.png](screenshots/AT-07-10.png) |
