import { NativeModules, Platform } from 'react-native';

import type { DebugState, PermissionStatus } from '../types/blocksite';

type BlockSiteModuleShape = {
  getDebugState(): Promise<DebugState>;
  getPermissionStatus(): Promise<PermissionStatus>;
  openAccessibilitySettings(): Promise<void>;
  openOverlaySettings(): Promise<void>;
  syncBlockRules(hosts: string[]): Promise<void>;
};

const { BlockSiteModule } = NativeModules;

const unavailableModule: BlockSiteModuleShape = {
  async getDebugState() {
    return {
      decision: Platform.OS === 'android' ? 'module-unavailable' : 'android-only',
      host: null,
      packageName: null,
      url: null,
    };
  },
  async getPermissionStatus() {
    return {
      accessibilityEnabled: false,
      canDrawOverlays: false,
    };
  },
  async openAccessibilitySettings() {},
  async openOverlaySettings() {},
  async syncBlockRules() {},
};

export const NativeBlockSite = (BlockSiteModule as BlockSiteModuleShape | undefined) ?? unavailableModule;
