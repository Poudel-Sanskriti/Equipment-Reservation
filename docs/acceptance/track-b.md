# Administrator acceptance checks

Use an isolated database for this walkthrough, for example `./gradlew run --args=track-b-demo.db`.
Capture the result on each supported desktop platform and attach screenshots to the submission.

| Check | Steps | Expected result |
|---|---|---|
| Equipment | Add a test item with a unique ID. Edit its name, then try to add a second item with the same ID. | The edited name appears in the catalog with the original ID. The duplicate is rejected. |
| Return to service | Add or select a non-operational item. Confirm its condition as Good or Fair in Equipment Management. | The catalog shows the restored condition and Operational status. |
| Pickup settings | Sign in as admin, open Settings, try 0, then save 45. Restart and reopen Settings. | Zero is rejected, and 45 is retained. |
| Checkout | Reserve an operational item as a borrower. As admin, find the reservation by borrower or item and check it out within its pickup window. | Checkout shows a confirmation time and the reservation appears on the Return tab. A reservation before its start or at its deadline is rejected. |
| Overdue | Leave a checkout open until after the scheduled end and refresh Overdue. | The row shows the scheduled end and elapsed overdue time. The item stays unavailable. |
| Return | Return the open checkout in Damaged condition. | The reservation is Completed, the open checkout disappears, and the item is non-operational. |
| Maintenance | Reserve an item, then open maintenance for it as admin. Review the affected reservation before confirming. Try reserving the item again and attempting checkout of the existing reservation. Close maintenance. | Existing records remain. New reservations and checkout are blocked while maintenance is open. The catalog updates when maintenance closes. |
| Permissions | Sign in as a borrower. | The admin controls are absent. |
