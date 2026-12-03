# Integration decision — 2026-12-03

## Acceptance
Do not declare replacement complete. The open decisive gap is unattended continuation of an ordinary ChatGPT conversation through a supported interface, including while the phone screen is off. No supported adapter for that exact requirement was established by this review. A local diagnostic action registry is not such an adapter.

## Documented alternatives
- Scheduled ChatGPT tasks: eligible paid plans can schedule hourly recurring tasks; active limits and normal usage allowances apply. These are bounded independent jobs, not an ordinary conversation completion event. https://help.openai.com/en/articles/10291617-scheduled-tasks-in-chatgpt
- Event-triggered Work: eligible accounts can respond to authorized GitHub pull request activity. It may require review or approval and is a Work task, not a way to send arbitrary turns to an existing ordinary chat. Appropriate use: review a specific PR once and report findings. No chained synthetic events or recursive trigger design. https://help.openai.com/en/articles/11145903-connecting-github-to-chatgpt
- Codex Cloud: supported remote coding tasks, can run when device is asleep; setup and plan limits apply. Independent task context, not ordinary-chat continuation. https://help.openai.com/en/articles/20001275-chatgpt-work-and-codex
- Responses API: supported asynchronous requests and API conversation state, separate from ordinary ChatGPT history and billing. Current promotional API credit program excludes Plus; no paid integration under the existing zero-extra-cost constraint. https://developers.openai.com/api/docs/guides/background ; https://developers.openai.com/api/docs/guides/conversation-state ; https://help.openai.com/en/articles/20001626-api-credits-benefit-for-eligible-chatgpt-subscriptions

## Decision
No new runtime implementation until a supported interface matching the actual requirements exists or the user explicitly changes the product scope. Do not treat periodic polling or other tools as a substitute for a supported chat interface. Retain the current user-directed workflow and report actual gaps. Do not add minor features solely to keep the loop running. Candidate fd1ec10fd821451e91c91d68a9f9c61c2dd97491: QA 47136858489 still in progress at review. Physical device acceptance (including live Termux and upgrade preservation) remains required. No schedule, paid API, new permission or external event trigger was enabled in this review.
