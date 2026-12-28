# Working on Dot Launcher

Start at the [documentation index](docs/index.md). Use the [source map](docs/architecture.md) to locate the implementation, the [agent workflows](docs/agent-workflows.md) for task-specific steps, and the [roadmap](docs/roadmap.md) for open work. Read the [maintenance history](docs/maintenance-history.md) when a task touches an older integration.

- Use the checked-in Gradle wrapper. Verify Java and resource changes with `./gradlew testDebugUnitTest lintDebug assembleDebug`. Use the [device checklist](docs/development.md#device-checklist) for Android behavior.
- Trace changes through the normal entry point. Reuse the feature's repository, preference access and use cases where they already own the behavior. Preserve existing config aliases, defaults and exported app, page and shortcut identities when changing persistence.
- For configuration changes, read the [JSON reference](docs/configuration.md#json-reference). Keep device exports and personal configs in Git-ignored `.local/`. Use synthetic app labels, notifications and device names in examples. Keep signing files private.
- Treat device preview, apply, permission grants, app installation and changing the default Home role as distinct operations. Confirm the target and stay within the requested operation. Preview a proposed config before applying it.
- Update the relevant guide when a feature, config contract or development command changes. Keep the docs index current when moving pages.
