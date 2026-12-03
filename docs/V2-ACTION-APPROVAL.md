# Local action approval binding

Each durable result transition advances a revision. The visible approval binds the revision and the full exact recommended ID list. The storage transaction rechecks both under lock before dispatch. Stale approvals, out-of-order diagnostics, duplicate execution identifiers and stale reconciliation are rejected. Only trusted, compiled read-only actions may be approved. No autonomous retry or external message submission. 151 Android tests expected.
