# Repository Architecture & Patch Standards

This repository builds APK patches (Kotlin) paired with Android runtime extensions (Java). Every patch and refactor must adhere to the following rules:

## 1. Separation of Concerns (Patches vs. Extensions)
- **Kotlin Patches (`patches/`):** Responsible ONLY for resource patching, fingerprint matching, and injecting minimal Smali hooks. Never put complex state management or fallback logic inside Smali strings.
- **Java Extensions (`extensions/`):** Responsible for all runtime state, shared preferences, API-level branching, and fallback handling. Keep Smali-to-Java bridges narrow (pass primitive types or arrays, not complex app objects).

## 2. Pipeline Consolidation & Single Source of Truth
- Avoid fragmented `write*` or `remap*` chains that re-query the same resources, colors, or fields.
- Resolve target fields/colors once in an `install*` or `capture*` step, return a typed data object/set, and pass it downstream to overlay/resource writers.

## 3. Bytecode & Smali Defensive Hardening
- **Fail fast at patch time:** Always validate bytecode assumptions with `check(...)` or descriptive `PatchException`s (e.g., verifying register counts, parameter types, and expected instruction opcodes) so APK updates fail loudly during patching rather than crashing at runtime.
- **Watch for `<clinit>` & delegate caches:** When hooking singleton palettes, themes, or config classes, check if secondary delegate/wrapper classes copy values during `<clinit>`. Redirect their getters to read live fields so toggling a feature OFF restores stock behavior cleanly.

## 4. Runtime State & Fallback Safety
- Never assume an overlay or runtime override succeeded just because a preference is enabled. Always verify active state (e.g., `isOverlayApplied`) before serving custom values.
- Trace every state transition (`Enabled <-> Disabled`, `Light <-> Dark <-> AMOLED`, `Custom <-> Fallback`) to ensure cached values (`last*` fields) invalidate properly.

## 5. Testing & Verification
- For any non-trivial runtime state or fallback logic in `extensions/`, add unit tests (Robolectric/JUnit) simulating failure modes (e.g., overlay failure, mode switching twice) to prevent regressions.
