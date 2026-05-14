export type PermissionStatus = {
  accessibilityEnabled: boolean;
  canDrawOverlays: boolean;
};

export type DebugState = {
  decision: string | null;
  host: string | null;
  packageName: string | null;
  url: string | null;
};
