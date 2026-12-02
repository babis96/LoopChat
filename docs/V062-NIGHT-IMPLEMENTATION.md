# V0.6.2 Night reliability checkpoint
V0.6.1 baseline: signed APK build 46914509956 succeeded; screen-off QA 46914510103 passed 28 instrumentation tests, including the same-route reload fixture.

V0.6.2 changes:
- Bounded read-only recovery before the first automatic send. Requires opt-in, exact route, zero attempts, no observed draft or pending operation, and either a durable user identity or a durable previously busy assistant identity. A fresh document and a changed completed reply must be verified before sending.
- Initial recovery without a recognizable user turn requires the same stable assistant identity, changed revision and previously observed generation. Mounted/ephemeral identities alone are insufficient.
- Engine timeout requests native guarded recovery rather than preemptively stopping an eligible session. Native policy checks fresh evidence, authorization, route and recovery budget; failure safely pauses without resend.
- Resource and duration checks precede recovery. Expired duration is checked again after asynchronous inspection before initiating a new operation.
- Common configuration changes retain the Activity/WebView. On actual Activity recreation, a matching instance-state token and latest journal permit read-only navigation restoration. No automatic execution or bypass of Android background start restrictions.
- Two additional Android regression tests for initial recovery policy and instance recreation route validation. Expected suite: 30 tests.
- JS sandbox regression results: 236 engine, 141 detection, 20 send-selection, 7305 synthetic reliability; total 7702 assertions passed with test adapters. Standard CI and physical device validation remain pending.
- Full independent service-owned browser/session lifecycle remains unimplemented. No guarantee if Android kills/suspends the process, service limits are reached, or network is unavailable.
One consolidated release and QA request, no paid services.
