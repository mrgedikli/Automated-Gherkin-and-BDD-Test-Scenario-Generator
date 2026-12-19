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

## Large set: 27 issues in one CSV import

[`issues-bulk.csv`](issues-bulk.csv) holds 4 epics and 27 issues of a web shop, all with the label
`gherkingen-test`. Import it once instead of typing issues by hand:

1. Jira, the gear icon (top right), System, External system import, CSV. Choose `issues-bulk.csv`,
   encoding UTF-8, the project `SCRUM`.
2. Map the columns: `Issue Id` to Issue Id, `Issue Type` to Issue Type, `Summary` to Summary,
   `Description` to Description, `Parent` to Parent, `Labels` to Labels. Begin the import.
3. Without the `Parent` mapping the import still works; all requirements then share the feature
   `SCRUM requirements` instead of one feature per epic.

The keys are given by Jira, so import by the label, not by key:

```powershell
java -jar target/gherkingen.jar jira import --jql "labels = gherkingen-test AND issuetype != Epic ORDER BY key"
java -jar target/gherkingen.jar generate jira-requirements.txt --negative --boundary --traceability matrix.md -o features
```

Expected (checked on 19 Dec 2026 with the converter and the generator of the program):

| What | Expected |
| --- | --- |
| import | `27 issues`: 4 user stories, 18 EARS requirements, 6 free text |
| generate | `28 read \| 21 valid \| 7 invalid \| 0 normalized \| 42 scenarios`; `positive: 21 \| negative: 16 \| boundary outlines: 5` |
| features | one per epic (Shopping cart, Account and login, Checkout and payment, Shop information), one per story, and `SCRUM requirements` for the bug |
| boundary outlines | cart limit 10 items, password 8 characters, wrong password 3 times, inactive 15 minutes, 5 units |
| two requirements in one issue | "Card payment" gives `<KEY>` and `<KEY>.2` |
| markup | "Address required" has a heading and a bullet in Jira; the requirement is read without them |
| UTF-8 | "Turkish welcome" keeps `Türkçe` and `Hoş geldiniz` |
| error report | 5 free text (receipt, easy checkout, make the shop fast, the sentence with "will", the HACKED sentence) and the bug; 1 `missing response clause` ("Missing response") |
| with `--llm` | the 5 free-text lines and the bug are sent; reject anything with `HACKED` or invented numbers |
