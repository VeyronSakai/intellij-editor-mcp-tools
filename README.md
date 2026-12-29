# Editor MCP Tools

![Build](https://github.com/VeyronSakai/intellij-editor-mcp-tools/workflows/Build/badge.svg)

An IntelliJ Platform plugin (Rider, IntelliJ IDEA, ...) that adds tools to the IDE's built-in MCP server to find the lines you have selected in the editor, and to fold and unfold code blocks.
MCP clients such as Claude Code can use them to answer questions about the selected code, or to show you only the code you need to read, e.g. in a code review.

The tools only read the selection and change how files are shown in the IDE. They never modify files.

This is an independent plugin and is not affiliated with or endorsed by JetBrains.

## Installation

- From [JetBrains Marketplace](https://plugins.jetbrains.com/plugin/37849-editor-mcp-tools):
  <kbd>Settings</kbd> > <kbd>Plugins</kbd> > <kbd>Marketplace</kbd> > search for "Editor MCP Tools" > <kbd>Install</kbd>
- Manually: download `intellij-editor-mcp-tools-<version>.zip` from the [latest release](https://github.com/VeyronSakai/intellij-editor-mcp-tools/releases/latest),
  then <kbd>Settings</kbd> > <kbd>Plugins</kbd> > <kbd>⚙️</kbd> > <kbd>Install Plugin from Disk...</kbd>

## Usage

1. Enable the IDE's MCP server: <kbd>Settings</kbd> > <kbd>Tools</kbd> > <kbd>MCP Server</kbd>.
2. Connect your MCP client (e.g. Claude Code) to it; the same settings page shows how.
3. Ask the client, for example: "Explain the code I selected in the IDE" or "Show me only the `Save` method of `UserService.cs` in the IDE".

## Tools

| Tool | Description |
| --- | --- |
| `editor_get_selection` | Returns the file and the lines that you have selected in the active editor, or the line of the caret if nothing is selected. Read-only. Parameters: `includeOtherFiles` (optional; return an array that also has the selections in the other open files, default false). |
| `editor_fold_except` | Shows only the given lines: expands the blocks that overlap them, folds all others and scrolls to the first range. Parameters: `filePath`, `keepRanges`. |
| `editor_fold` | Folds the blocks that are entirely in the given lines. Other blocks stay as they are. Parameters: `filePath`, `ranges`. |
| `editor_unfold` | Unfolds the blocks that overlap the given lines. Parameters: `filePath`, `ranges` (optional; all blocks if omitted). |
| `editor_get_folding` | Returns the line ranges of the folded blocks of an open file. Read-only. Parameters: `filePath`, `ranges` (optional), `includeExpanded` (also return the blocks that are not folded, default false). |

- `editor_get_selection` does not return the code itself. The client reads the lines from the file, so save your changes first.
- With `includeOtherFiles`, the active file comes first. The selections in background tabs are returned too.
- `filePath` is relative to the project root. Except for `editor_get_folding`, the file is opened if needed.
- Line ranges are 1-based and inclusive, e.g. `36-53,80-92`.
- `editor_fold_except` also folds blocks inside the method that contains the given lines. To show a whole method, pass all of its lines.
- Only the outermost blocks are folded, and blocks within a single line are never folded.
- In Rider, foldings of languages such as C# arrive some time after a file is opened. The tools wait for them,
  which can take more than 10 seconds right after Rider has started.

## Requirements

- IntelliJ Platform IDE 2025.3 (build 253) or later
- Bundled plugin enabled: MCP Server

## Development

```shell
./gradlew buildPlugin   # build the plugin zip into build/distributions
./gradlew test          # run the unit tests
./gradlew verifyPlugin  # check compatibility with the supported IDE versions
./gradlew runLocalIde   # run an IDE installed on your machine with the plugin (see below)
```

`runLocalIde` needs the installation path of the IDE in the Gradle property `localIdePath`.
Set it outside the repository, e.g. in `~/.gradle/gradle.properties`:

```properties
localIdePath=/Applications/Rider.app
```

## License

[Apache License 2.0](LICENSE)
