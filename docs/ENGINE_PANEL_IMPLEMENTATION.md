# Engine panel implementation

## UI component

`android/app/src/main/java/com/catur/app/EnginePanelView.java` adds a native in-process panel with:

- dark rounded panel attached to the current Activity's decor FrameLayout;
- collapsible header;
- evaluation, depth, best move and principal-variation fields;
- current FEN display;
- explicit analysis availability status;
- UI-thread-safe rendering methods.

This is an in-app view, not an Android system overlay. It does not request `SYSTEM_ALERT_WINDOW`, Accessibility, MediaProjection, usage access, or root.

## Integration contract

The host Activity must call:

```java
EnginePanelView panel = EnginePanelView.attach(activity, analysisAllowed);
```

The caller must derive `analysisAllowed` from a verified context. Keep it false during active human-vs-human online games. Only enable it for permitted practice/training/bot contexts or after a game has ended.

Feed FEN from the internal board model through `updatePosition(fen)`. Feed completed UCI results through `render(new EngineSnapshot(...))`.

## Current limitations

This commit adds the reusable panel UI source and its integration contract. It does not claim that the proprietary Chess.com APK has been patched, that the view is already injected into its Activity, or that Stockfish is connected. The previous remote build sandbox was reset during APK rebuilding, so the APK patch must be recreated and rebuilt in a fresh workspace.

## Hook definition

A position hook is a small call inserted at a point where the chess app already updates its authoritative board state. It reads the current standard position, converts it to FEN, and passes it to the panel/analysis controller. It does not inspect pixels or another app's UI.
