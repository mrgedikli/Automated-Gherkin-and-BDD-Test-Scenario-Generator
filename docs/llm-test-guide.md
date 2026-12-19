# Testing the LLM normalization with OpenAI

Automatic tests (no key needed): `mvn clean verify` runs `HttpLlmServiceGatewayTest` (a real HTTPS exchange
with a server on this computer), `LlmCliTest` and the Cucumber scenarios. This guide is the test by hand
with the real service, about fifteen minutes.

## 1. An API key
The ChatGPT plans (Plus, Business, Enterprise) and the API are billed separately: a ChatGPT subscription
does not pay for API calls. Check the current rules in OpenAI's
[billing help](https://help.openai.com/en/articles/9039756-managing-billing-for-chatgpt-and-the-api-platform).

1. Sign in at platform.openai.com with the account of the team and add a payment method or prepaid credit
   under Billing. A few dollars are enough: a test sends one short sentence per free-text requirement.
2. Open the page API keys, create a key in a project made for the test (name `gherkingen-test`), copy it.
   It is shown once.
3. Choose a model from the Models page of your account. A small, cheap model is enough. The program sends
   only the model name and two messages, no other setting, so every chat model accepts the request.

## 2. Settings
In the folder you start the program from, `gherkingen.properties` (it is in `.gitignore`):
```properties
llm.endpoint=https://api.openai.com/v1/chat/completions
llm.model=<the model you chose>
```
In the terminal (the key never goes into a file or a message):
```powershell
$env:GHERKINGEN_LLM_API_KEY = "<key>"
```

## 3. Command line
```powershell
java -jar target/gherkingen.jar generate samples/notes.txt --llm --verbose
```

| Step | Expected |
| --- | --- |
| first run | asks once whether free text may be sent to a third party; `y` |
| each free-text line | shows the original and the rewrite (valid EARS); accept or reject |
| accepted | scenarios tagged `@llm-normalized`; the summary counts them as normalized |
| rejected | the requirement is in the error report with "normalization rejected" |
| wrong key | report says `LLM service unavailable ... HTTP 401: the key was refused`; the key is not printed |
| wrong model name | `HTTP 404` or `HTTP 400` with a hint to check `llm.model` |
| no credit | `HTTP 429 ... no credit left on the API account` |
| without `--llm` | nothing leaves the computer; free text is reported as needing normalization |

Also try the Jira way: a free-text issue (for example `Make it fast`) imported with `jira import`, then
`generate jira-requirements.txt --llm`.

## 4. Window
Tick "LLM normalization of free text", Generate; the window asks for consent and shows each rewrite.

## 5. Afterwards
Delete the key on the API keys page. Write the result below.

| Date | Model | Result |
| --- | --- | --- |
| 18 Dec 2026 | gpt-6-luna (endpoint /v1/chat/completions) | First run without credit: `HTTP 429 ... no credit left`, explained in the report, key not printed. After credit was added: both free-text lines of `samples/notes.txt` were rewritten as one valid EARS sentence each, accepted, tagged `@llm-normalized`, 2 scenarios written. |

What to watch: the model may add details that are not in the original. "Make the app fast" became "... shall respond within 1 second": the number is the model's guess, not a requirement of the author. This is why every rewrite is shown and has to be accepted; reject or correct such a rewrite. On 19 December 2026 the window and the Jira-issue path were tried with the real service as well (see `manual-tests/README.md`, Record).

## Settings from the window (after PR 25)

`File > LLM settings...` shows the address of the service and the model name of `gherkingen.properties` and saves a change (other lines of the file stay). It says whether the key variable is set, but never shows the key: the key still comes only from the environment variable. The header of the window shows `LLM ready` with the model name when both the settings and the key are present.
