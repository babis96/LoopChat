# In-chat continuation — supported manual route

Status: 2026-12-03. The exact follow-up text offered by an in-chat continuation control was received in the same conversation. This verifies receipt, not independent unattended execution or a public integration API.

## Scope
Ordinary ChatGPT conversation only. No Work, scheduled jobs, paid API, extra credits, automated extraction, or usage-limit bypass. No new Android installation is needed for this route. The control requires a deliberate user tap. Availability may vary by client.

## Reusable activation prompt (Greek)

Ενεργοποίησε τον ΤΒ στην παρούσα κανονική συνομιλία. Εκτέλεσε πραγματική εργασία και QA, διόρθωσε σφάλματα και συνέχισε με το επόμενο ουσιαστικό βήμα στην ίδια απάντηση. Στόχευσε σε τουλάχιστον πέντε κύκλους μόνο εφόσον υπάρχει αρκετή εργασία. Μην επαναλαμβάνεις ολοκληρωμένα βήματα, μην επινοείς αποτελέσματα, μην ενεργοποιείς Work, προγραμματισμένες εργασίες ή πληρωμένο API και μην δημιουργείς πρόσθετη χρέωση. Κατέγραψε παραδοτέα, πραγματικό αριθμό κύκλων, εμπόδια και συγκεκριμένο επόμενο βήμα. Αν υπάρχει πραγματική εκτελέσιμη συνέχεια, πρόσθεσε λειτουργικό κουμπί Συνέχεια ΤΒ που υποβάλλει την επόμενη εντολή μόνο όταν το πατήσω, εφόσον υποστηρίζεται. Αν ολοκληρώθηκε το έργο ή απαιτείται παρέμβαση, μην εμφανίσεις κουμπί συνέχειας.

## Exit criteria
- CONTINUE: a specific executable next step exists; optional user-tapped control.
- COMPLETE: all acceptance criteria satisfied; no continuation control.
- BLOCKED: user input/permission or unsupported capability is required; state it explicitly, no automatic retry.
- Unknown or ambiguous outcome: do not replay an action without verification.

## Device observations
Native app launch and manual prompt handoff demonstrated. Selected text menu did not offer LoopChat. In-chat route received the exact requested continuation. Full native unattended continuation is NOT verified or implemented. Do not equate manual one-tap continuation with automatic completion detection.

## References
https://help.openai.com/en/articles/20001723-using-the-new-experience-in-the-chatgpt-mobile-app
https://openai.com/en-GB/policies/eu-terms-of-use/
