# AGENTS.md

This file provides guidance to AI coding agents when working with code in this repository.

## Project context

Before implementing changes in any service project (e.g., auction_tracker_api, immersion_tracker_api), always read that service's README.md first.

Do not automatically add README documentation for every new feature, implementation detail, or one-off migration. Update READMEs when explicitly requested or when existing setup, usage, or project guidance would otherwise become inaccurate.

## Build and test commands

- Build all: `bazel build //...`
- Build specific API: `bazel build //service_name_api:all` (e.g., `//immersion_tracker_api:all`)
- Test all: `bazel test //...`
- Test specific API: `bazel test //service_name_api:all`
- Test single class: `bazel test --test_filter=ClassName //service_name_api:target`
- Test single method: `bazel test --test_filter=ClassName.methodName //service_name_api:target`
- Format code: `bazel run //:format`
- Tidy Bazel modules: `bazel mod tidy`

## Commit message guidelines

- Write commit subjects in imperative mood (e.g., `Implement backup upload flow`)
- Use Sentence case for commit subjects
- Do not prefix commit subjects with conventional commit types (e.g., avoid `feat:`, `fix:`, `chore():`) or service names (e.g., avoid `anki_backup_api: Implement backup`)
- Follow existing repository commit history patterns for concise, action-oriented subjects

## Steps after task completion

Always run these commands after completing a task:

1. First, perform a code review of generated code
2. Then, run tests to ensure everything works: `bazel test //...` (or scope to directories changed, e.g., `bazel test //auction_tracker_api:all`)
3. Then, tidy up Bazel module dependencies: `bazel mod tidy`
4. Finally, format all code files: `bazel run //:format`

These commands should be run:

- After completing a feature or bug fix
- Before creating a pull request
- After addressing review comments that involved code changes
- Any time significant code modifications have been made

## Code review checklist

When performing the code review step, check for:

- **Comment quality**: Remove comments that don't add value over what is already communicated in the code
- **Code clarity**: Verify that the code is self-explanatory and follows established patterns
- **Style consistency**: Check that the code follows all style guidelines and matches surrounding code
- **Unnecessary complexity**: Simplify code where possible without losing functionality

## Error handling philosophy

- Always prefer failing loudly rather than adding fallbacks or silent handling
- Do not add defensive null checks, default values, or silent skips to mask broken invariants
- If data is in an unexpected state, let the error surface so the root cause can be fixed
- Validate expected external input and operational failures where they can be handled meaningfully; do not add checks solely to reassert an internal method's contract, such as verifying that a lookup result matches the identifier passed to it
- Handle expected operational failures only where the caller can meaningfully recover or show useful feedback
- Trust backend contracts and established frontend flow for invariants; do not duplicate validation of request state the backend owns or fields the frontend flow guarantees, such as a selected product having an external ID
- Treat identifiers owned by another vertical as opaque. Do not call that vertical only to pre-validate an identifier; call its service when an operation actually needs its metadata or behavior and let it validate then. If a local operation requires membership in a list already fetched from that service, fail clearly when the identifier is absent instead of making a second lookup as a fallback
- Avoid null guards around request values when the next owning service already validates them or the established caller contract guarantees them. Keep validation at the boundary that owns the contract, and let unexpected nulls fail visibly

## Bazel guidelines

- Use kebab-case (skewer-case) for all Bazel target names (e.g., `update-fixtures-handler`)
- Group targets in BUILD.bazel files with production code first (lib, handlers) followed by tests (test-lib, unit-tests, integration-tests)
- When build or test errors occur, fix the underlying code issues rather than modifying tests to accept buggy code
- Address build errors first, then test failures

## Infrastructure guidelines

- When adding new Lambda handlers to a service's `infra/main.tf` (new entries in `lambdas` and `endpoints`), always add the corresponding artifact mapping to `tools/deploy/manifest.json` — the deploy pipeline reads this manifest to build and upload the correct jars

## Java style guidelines

- Use Google Java Format (enforced by formatter)
- Use `var` for variables when type is obvious from assignment
- Assign `Map.Entry` key and value accessors to explicitly named local variables before using them
- Explicit type declarations only when not clear from right side of assignment
- Do not include comments on classes and methods - code should be self-explanatory
- No Javadoc on classes or methods
- Code comments should only be used when something is truly non-obvious and needs explaining
- All comments should be lowercase with rare exceptions for proper nouns
- Exception handling: Public methods should call private implementation methods that can throw
- Public methods should preserve explicitly declared checked exceptions. Wrap other implementation exceptions in runtime exceptions only when the public contract does not expose them.
- Do not catch and rethrow `ServiceException` just to pass it through. Let it propagate unless the current boundary must translate its meaning or handle it.
- Let exceptions bubble up naturally when appropriate instead of unnecessarily catching them
- Always use imports instead of fully qualified names (e.g., `import java.util.ArrayList;` instead of `java.util.ArrayList`)
- Put `RequestContext` first in every method that accepts it.
- When a signature gains a required parameter, update every call site; do not add an overload, default, or dummy wrapper to avoid touching existing callers
- Keep DynamoDB item `create` methods as persistence mappers: accept attribute values as they should be stored, including precomputed IDs and their standalone fields. Do not pass domain objects into item creation to validate them or derive business IDs there; keep that logic in the caller. Item creation may derive persistence keys and initialize storage fields.
- Members are public or private. Package-private is allowed only when annotated `@VisibleForTesting`
- Classes with only static methods are ordinary public classes: do not mark them `final` or add a private constructor to prevent instantiation

## Testing guidelines

- Test naming: `Test.java` (unit), `IntegrationTest.java` (integration), `E2ETest.java` (end-to-end)
- Test method naming: camelCase, no underscores, use pattern methodNameShouldActionWhenCondition
- Test structure: Organize with "arrange", "act", "assert" comments (always lowercase)
- Use AssertJ assertions with static imports: `import static org.assertj.core.api.Assertions.assertThat;`
- Only use the `.as()` method when the assertion is not self-explanatory
- Unit tests: No network dependencies, use fakes over mocks
- Test current behavior and lasting requirements, not the absence of superseded functionality. When behavior changes, update or remove obsolete tests instead of adding assertions solely to forbid the old behavior. Keep negative tests that protect current requirements, such as validation, access control, and preventing unintended actions.
- Before adding a test, check existing coverage. Extend or combine tests that repeat the same setup and behavior, and use parameterized cases for distinct inputs with the same expectation. Keep separate tests when they cover distinct requirements or make failures easier to understand. Exercise production code rather than recreating its logic in test scaffolding.
- Test fakes should model happy paths only; do not add failure injection or tests that exercise fake failure behavior
- Integration tests: Use local dependencies (Testcontainers), test component interactions
- E2E tests: Build local stack of complete system, test real user workflows
- With DynamoDB test containers, no need to clean up data after tests - containers are reset between tests
- Keep test fixtures and setup self-contained in the test file that uses them. Do not extract shared fixture factories or helpers across test files just to reduce duplication; keep construction inline unless a shared test utility has clear value or is explicitly requested.
- Maintain a testing pyramid: many unit tests, fewer integration tests, fewest E2E tests

## Asynchronous code guidelines

- In TypeScript and JavaScript, avoid IIFEs. Prefer named functions in the narrowest useful scope, and keep simple derived expressions inline. For async work, use a named async function and call it directly; use `void` only when intentionally starting work without awaiting it.
- Prefer `async`/`await` over promise chains when it keeps asynchronous control flow clear.

## Service consistency

- Keep client DTOs data-only, including request and response types and their enums. Put validation, derived values, and business rules in the server code that owns them.
- Check other services for corresponding boilerplate or similar functionality
- Use existing implementations as examples for new code
- Follow established style and structure precisely
- Don't invent new patterns when existing ones can be adapted
- Use snake_case for DynamoDB attribute names (e.g., `home_team`, `date_time`)
- Avoid truncated words in identifiers and attribute names (e.g., `sequence_number` not `seq`, `quantity` not `qty`); well-established abbreviations like `id`, `url`, and `api` are fine
- Use standard method verbs in all languages: `get` returns a single item, `find` returns multiple items (collections like List, Set, Collection), and mutations use `create`, `update`, `delete`
- Use `continuation` naming for pagination tokens in API contracts and method parameters (request parameter `continuation`, response field `next_continuation`); never `cursor` or `page_token`
- Persist domain values independently from DynamoDB access-pattern keys: when `pk`, `sk`, or a `gsi*` key encodes a domain value, also store that value as a standalone attribute (for example, store `fingerprint` as well as `gsi2pk`)
- Before starting implementation, identify similar features in existing services
- During implementation, maintain consistent naming conventions across similar components
- Preserve method signatures and parameter ordering where applicable
- Respect existing error handling and logging patterns
