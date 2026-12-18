# Jira issues for the hand test

Create these in a free Jira Cloud project (key `SCRUM` below; use your own key). Paste the description as written.

| # | Type | Summary | Description |
| --- | --- | --- | --- |
| 1 | Story | Add to cart | `As a customer, I want to add items to the cart, so that I can buy several products.` then three lines: `Given the product is in stock`, `When the customer adds the product to the cart`, `Then the cart shows the product` |
| 2 | Task | Out of stock message | `If the product is out of stock, then the system shall display the message "Out of stock".` |
| 3 | Task | Password length | `If the password is shorter than 8 characters, then the system shall display the message "Password too short".` |
| 4 | Task | Make it fast | (empty description: the summary is used as free text) |
| 5 | Task | Receipt | `Customers get a receipt by email after paying` (free text) |
| 6 | Task | Broken EARS | `When the user clicks Save, the system will save the form.` (invalid: no `shall`) |
| 7 | Bug | Not a requirement | `Crash on start.` (a bug, imported like any issue; check what you get) |

Keys follow the order of creation (`SCRUM-1` ... `SCRUM-7` in a new project). Write the real keys into the table
of `manual-tests/README.md`, section J, before you start.
