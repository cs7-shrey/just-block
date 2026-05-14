import { StatusBar } from 'expo-status-bar';
import { useCallback, useEffect, useMemo, useState } from 'react';
import {
  Alert,
  Pressable,
  RefreshControl,
  SafeAreaView,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  View,
} from 'react-native';

import { NativeBlockSite } from './src/native/blocksite';
import { loadBlockRules, saveBlockRules } from './src/storage/blockRules';
import type { DebugState, PermissionStatus } from './src/types/blocksite';
import { normalizeHost } from './src/utils/normalizeHost';

const EMPTY_PERMISSIONS: PermissionStatus = {
  accessibilityEnabled: false,
  canDrawOverlays: false,
};

const EMPTY_DEBUG: DebugState = {
  decision: null,
  host: null,
  packageName: null,
  url: null,
};

export default function App() {
  const [input, setInput] = useState('');
  const [rules, setRules] = useState<string[]>([]);
  const [permissions, setPermissions] = useState<PermissionStatus>(EMPTY_PERMISSIONS);
  const [debugState, setDebugState] = useState<DebugState>(EMPTY_DEBUG);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);

  const refreshNativeState = useCallback(async () => {
    const [nextPermissions, nextDebugState] = await Promise.all([
      NativeBlockSite.getPermissionStatus(),
      NativeBlockSite.getDebugState(),
    ]);

    setPermissions(nextPermissions);
    setDebugState(nextDebugState);
  }, []);

  useEffect(() => {
    const bootstrap = async () => {
      try {
        const storedRules = await loadBlockRules()
        setRules(storedRules);
        await NativeBlockSite.syncBlockRules(storedRules);
        await refreshNativeState();
      } catch {
        Alert.alert('Setup error', 'BlockSite could not load the current configuration.');
      } finally {
        setLoading(false);
      }
    };

    void bootstrap();
  }, [refreshNativeState]);

  const persistRules = useCallback(async (nextRules: string[]) => {
    setRules(nextRules);
    await saveBlockRules(nextRules);
    await NativeBlockSite.syncBlockRules(nextRules);
    await refreshNativeState();
  }, [refreshNativeState]);

  const addRule = useCallback(async () => {
    const host = normalizeHost(input);

    if (!host) {
      Alert.alert('Invalid website', 'Enter a hostname like youtube.com or https://youtube.com.');
      return;
    }

    if (rules.includes(host)) {
      Alert.alert('Already blocked', `${host} is already in your block list.`);
      return;
    }

    setInput('');
    await persistRules([...rules, host].sort());
  }, [input, persistRules, rules]);

  const removeRule = useCallback(async (host: string) => {
    await persistRules(rules.filter((rule) => rule !== host));
  }, [persistRules, rules]);

  const onRefresh = useCallback(async () => {
    setRefreshing(true);
    try {
      await refreshNativeState();
    } finally {
      setRefreshing(false);
    }
  }, [refreshNativeState]);

  const missingPermissions = useMemo(() => {
    const labels: string[] = [];
    if (!permissions.accessibilityEnabled) {
      labels.push('Accessibility');
    }
    if (!permissions.canDrawOverlays) {
      labels.push('Overlay');
    }
    return labels;
  }, [permissions]);

  return (
    <SafeAreaView style={styles.safeArea}>
      <StatusBar style="dark" />
      <ScrollView
        contentContainerStyle={styles.content}
        refreshControl={<RefreshControl onRefresh={onRefresh} refreshing={refreshing} />}
      >
        <View style={styles.hero}>
          <Text style={styles.kicker}>BlockSite</Text>
          <Text style={styles.title}>Chrome blocking, one clear step at a time.</Text>
          <Text style={styles.subtitle}>
            Add hosts here, turn on Accessibility and Overlay permissions, then check the debug
            panel after opening Chrome.
          </Text>
        </View>

        <View style={styles.section}>
          <Text style={styles.sectionTitle}>Blocked sites</Text>
          <View style={styles.composer}>
            <TextInput
              autoCapitalize="none"
              autoCorrect={false}
              editable={!loading}
              onChangeText={setInput}
              onSubmitEditing={() => void addRule()}
              placeholder="youtube.com"
              placeholderTextColor="#8B8D98"
              style={styles.input}
              value={input}
            />
            <Pressable onPress={() => void addRule()} style={styles.primaryButton}>
              <Text style={styles.primaryButtonText}>Add</Text>
            </Pressable>
          </View>

          <View style={styles.ruleList}>
            {rules.length === 0 ? (
              <Text style={styles.emptyText}>No blocked hosts yet.</Text>
            ) : (
              rules.map((host) => (
                <View key={host} style={styles.ruleRow}>
                  <Text style={styles.ruleHost}>{host}</Text>
                  <Pressable onPress={() => void removeRule(host)} style={styles.secondaryButton}>
                    <Text style={styles.secondaryButtonText}>Remove</Text>
                  </Pressable>
                </View>
              ))
            )}
          </View>
        </View>

        <View style={styles.section}>
          <Text style={styles.sectionTitle}>Permissions</Text>
          <View style={styles.statusRow}>
            <Text style={styles.statusLabel}>Accessibility</Text>
            <Text style={permissions.accessibilityEnabled ? styles.okText : styles.warnText}>
              {permissions.accessibilityEnabled ? 'Enabled' : 'Needed'}
            </Text>
          </View>
          <View style={styles.statusRow}>
            <Text style={styles.statusLabel}>Overlay</Text>
            <Text style={permissions.canDrawOverlays ? styles.okText : styles.warnText}>
              {permissions.canDrawOverlays ? 'Enabled' : 'Needed'}
            </Text>
          </View>
          <View style={styles.actionRow}>
            <Pressable
              onPress={() => void NativeBlockSite.openAccessibilitySettings()}
              style={styles.secondaryButtonWide}
            >
              <Text style={styles.secondaryButtonText}>Open Accessibility</Text>
            </Pressable>
            <Pressable
              onPress={() => void NativeBlockSite.openOverlaySettings()}
              style={styles.secondaryButtonWide}
            >
              <Text style={styles.secondaryButtonText}>Open Overlay</Text>
            </Pressable>
          </View>
          <Text style={styles.helperText}>
            {missingPermissions.length === 0
              ? 'Everything needed for the Chrome prototype is enabled.'
              : `Still needed: ${missingPermissions.join(' and ')}.`}
          </Text>
        </View>

        <View style={styles.section}>
          <Text style={styles.sectionTitle}>Native debug</Text>
          <DebugRow label="Browser package" value={debugState.packageName} />
          <DebugRow label="Visible URL" value={debugState.url} />
          <DebugRow label="Normalized host" value={debugState.host} />
          <DebugRow label="Decision" value={debugState.decision} />
          <Text style={styles.helperText}>
            Pull to refresh after opening Chrome if this panel looks stale.
          </Text>
        </View>
      </ScrollView>
    </SafeAreaView>
  );
}

function DebugRow({ label, value }: { label: string; value: string | null }) {
  return (
    <View style={styles.debugRow}>
      <Text style={styles.debugLabel}>{label}</Text>
      <Text style={styles.debugValue}>{value || '-'}</Text>
    </View>
  );
}

const styles = StyleSheet.create({
  safeArea: {
    flex: 1,
    backgroundColor: '#F4F1EA',
  },
  content: {
    gap: 18,
    padding: 20,
  },
  hero: {
    gap: 10,
    paddingVertical: 8,
  },
  kicker: {
    color: '#E45F57',
    fontSize: 15,
    fontWeight: '700',
  },
  title: {
    color: '#22242B',
    fontSize: 30,
    fontWeight: '800',
  },
  subtitle: {
    color: '#5D616E',
    fontSize: 16,
    lineHeight: 23,
  },
  section: {
    backgroundColor: '#FFFFFF',
    borderColor: '#E7E2D8',
    borderRadius: 8,
    borderWidth: 1,
    gap: 14,
    padding: 16,
  },
  sectionTitle: {
    color: '#22242B',
    fontSize: 18,
    fontWeight: '700',
  },
  composer: {
    flexDirection: 'row',
    gap: 10,
  },
  input: {
    flex: 1,
    backgroundColor: '#F7F5F0',
    borderColor: '#D8D2C6',
    borderRadius: 8,
    borderWidth: 1,
    color: '#22242B',
    fontSize: 16,
    minHeight: 52,
    paddingHorizontal: 14,
  },
  primaryButton: {
    alignItems: 'center',
    backgroundColor: '#41C399',
    borderRadius: 8,
    justifyContent: 'center',
    minHeight: 52,
    minWidth: 84,
    paddingHorizontal: 18,
  },
  primaryButtonText: {
    color: '#FFFFFF',
    fontSize: 16,
    fontWeight: '700',
  },
  ruleList: {
    gap: 10,
  },
  emptyText: {
    color: '#777C88',
    fontSize: 15,
  },
  ruleRow: {
    alignItems: 'center',
    backgroundColor: '#F7F5F0',
    borderRadius: 8,
    flexDirection: 'row',
    justifyContent: 'space-between',
    minHeight: 58,
    paddingHorizontal: 14,
  },
  ruleHost: {
    color: '#22242B',
    flex: 1,
    fontSize: 16,
    fontWeight: '600',
  },
  secondaryButton: {
    alignItems: 'center',
    borderColor: '#D8D2C6',
    borderRadius: 8,
    borderWidth: 1,
    justifyContent: 'center',
    minHeight: 40,
    minWidth: 84,
    paddingHorizontal: 14,
  },
  secondaryButtonWide: {
    alignItems: 'center',
    borderColor: '#D8D2C6',
    borderRadius: 8,
    borderWidth: 1,
    flex: 1,
    justifyContent: 'center',
    minHeight: 48,
    paddingHorizontal: 14,
  },
  secondaryButtonText: {
    color: '#22242B',
    fontSize: 15,
    fontWeight: '600',
  },
  statusRow: {
    flexDirection: 'row',
    justifyContent: 'space-between',
  },
  statusLabel: {
    color: '#3E4250',
    fontSize: 16,
  },
  okText: {
    color: '#1F9C78',
    fontSize: 16,
    fontWeight: '700',
  },
  warnText: {
    color: '#C45F32',
    fontSize: 16,
    fontWeight: '700',
  },
  actionRow: {
    flexDirection: 'row',
    gap: 10,
  },
  helperText: {
    color: '#707482',
    fontSize: 14,
    lineHeight: 20,
  },
  debugRow: {
    gap: 4,
  },
  debugLabel: {
    color: '#707482',
    fontSize: 13,
    fontWeight: '600',
  },
  debugValue: {
    color: '#22242B',
    fontSize: 15,
  },
});
