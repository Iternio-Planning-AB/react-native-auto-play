import {
  type AlertPriority,
  AutoPlayModules,
  type CleanupCallback,
  HybridAutoPlay,
  HybridVoice,
} from '@iternio/react-native-auto-play';
import { Buffer } from 'buffer';
import { useEffect, useState } from 'react';
import {
  Button,
  PermissionsAndroid,
  Platform,
  StatusBar,
  StyleSheet,
  Switch,
  Text,
  useColorScheme,
  View,
} from 'react-native';
import { SafeAreaProvider, SafeAreaView } from 'react-native-safe-area-context';
import { AutoTrip } from './config/AutoTrip';
import { playPCM } from './PCMPlayer';
import {
  actionDismissAlert,
  actionShowAlert,
  addAlertLog,
  clearAlertLog,
} from './state/alertSlice';
import { setRecording } from './state/audioSlice';
import { actionStartNavigation, actionStopNavigation } from './state/navigationSlice';
import { useAppSelector, useAppStore } from './state/store';
import TelemetryView from './TelemetryView';
import saveVoiceRecording from './utils/saveVoiceRecording';

function App() {
  const isDarkMode = useColorScheme() === 'dark';

  useEffect(() => {
    const remove = HybridAutoPlay.addListenerRenderState(AutoPlayModules.App, (state) => {
      console.log('*** AppState', state);
    });

    return () => remove();
  }, []);

  return (
    <SafeAreaProvider>
      <StatusBar barStyle={isDarkMode ? 'light-content' : 'dark-content'} />
      <AppContent />
    </SafeAreaProvider>
  );
}

function Toggle({
  label,
  value,
  onValueChange,
}: {
  label: string;
  value: boolean;
  onValueChange: (value: boolean) => void;
}) {
  return (
    <View style={styles.toggleRow}>
      <Text>{label}</Text>
      <Switch value={value} onValueChange={onValueChange} />
    </View>
  );
}

function AppContent() {
  const { dispatch, getState } = useAppStore();

  const isNavigating = useAppSelector((state) => state.navigation.isNavigating);
  const selectedTrip = useAppSelector((state) => state.navigation.selectedTrip);

  const [sessionId, setSessionId] = useState(HybridAutoPlay.getCurrentSessionId());
  const [isRootVisible, setIsRootVisible] = useState(false);
  const [savedVoiceRecording, setSavedVoiceRecording] = useState('');
  const [sameAlertId, setSameAlertId] = useState(false);
  const [alertCancelPrimary, setAlertCancelPrimary] = useState(false);
  const [alertHasTimer, setAlertHasTimer] = useState(true);
  const [alertNotification, setAlertNotification] = useState(false);
  const alertLog = useAppSelector((state) => state.alert.log);

  const showAlert = (priority: AlertPriority) =>
    dispatch(
      actionShowAlert({
        priority,
        sameId: sameAlertId,
        cancelPrimary: alertCancelPrimary,
        noTimer: !alertHasTimer,
        notification: alertNotification,
      })
    );

  const setAlertNotificationEnabled = async (enabled: boolean) => {
    // the Android Auto fallback is a phone notification, which needs the permission on 13+
    if (enabled && Platform.OS === 'android' && Platform.Version >= 33) {
      const result = await PermissionsAndroid.request(
        PermissionsAndroid.PERMISSIONS.POST_NOTIFICATIONS
      );
      if (result !== PermissionsAndroid.RESULTS.GRANTED) {
        dispatch(addAlertLog('POST_NOTIFICATIONS not granted, no notification fallback'));
      }
    }
    setAlertNotification(enabled);
  };

  useEffect(() => {
    const listeners: Array<CleanupCallback> = [];

    listeners.push(HybridAutoPlay.addListener('didConnect', (id) => setSessionId(id)));
    listeners.push(HybridAutoPlay.addListener('didDisconnect', () => setSessionId(undefined)));
    listeners.push(
      HybridAutoPlay.addListenerRenderState('AutoPlayRoot', (state) =>
        setIsRootVisible(state === 'didAppear')
      )
    );

    return () => {
      for (const remove of listeners) {
        remove();
      }
    };
  }, []);

  return (
    <SafeAreaView style={styles.container}>
      <Text>
        AutoPlay connected: {sessionId === undefined ? 'false' : `true (session ${sessionId})`}
      </Text>
      <Text>Head unit root visible: {String(isRootVisible)}</Text>
      <Text>isNavigating: {String(isNavigating)}</Text>
      <Text>selectedTrip: {JSON.stringify(selectedTrip)}</Text>
      {Platform.OS === 'android' ? <TelemetryView /> : null}
      {isNavigating ? (
        <Button
          title="stop navigation"
          onPress={() => {
            dispatch(actionStopNavigation());
          }}
        />
      ) : (
        <Button
          title="start navigation"
          onPress={() => {
            dispatch(
              actionStartNavigation({
                tripId: AutoTrip[0].id,
                routeId: AutoTrip[0].routeChoices[0].id,
              })
            );
          }}
        />
      )}
      <View style={{ marginTop: 16 }}>
        <Text>Navigation alerts</Text>
        <View style={styles.buttonRow}>
          <Button title="low prio" onPress={() => showAlert('low')} />
          <Button title="medium prio" onPress={() => showAlert('medium')} />
          <Button title="high prio" onPress={() => showAlert('high')} />
          <Button title="dismiss" onPress={() => dispatch(actionDismissAlert())} />
        </View>
        <Toggle label="shared id" value={sameAlertId} onValueChange={setSameAlertId} />
        <Toggle
          label="dismiss as primary action"
          value={alertCancelPrimary}
          onValueChange={setAlertCancelPrimary}
        />
        <Toggle label="timer" value={alertHasTimer} onValueChange={setAlertHasTimer} />
        <Toggle
          label="notification when backgrounded"
          value={alertNotification}
          onValueChange={(value) => void setAlertNotificationEnabled(value)}
        />
        {alertLog.map((entry, index) => (
          // biome-ignore lint/suspicious/noArrayIndexKey: the log only grows at its end
          <Text key={index} style={styles.alertLog}>
            {entry}
          </Text>
        ))}
        {alertLog.length > 0 ? (
          <Button title="clear alert log" onPress={() => dispatch(clearAlertLog())} />
        ) : null}
        <Text>Saved recording: {savedVoiceRecording}</Text>
        <View style={styles.buttonRow}>
          <Button
            title="record audio"
            onPress={async () => {
              const granted = await HybridVoice.requestVoiceInputPermission();
              if (!granted) {
                return;
              }

              void HybridVoice.startVoiceInput({ preferSpeechToText: true }).then((result) => {
                if (result.audio) {
                  console.log(`received ${result.audio.byteLength} bytes`);
                  dispatch(
                    setRecording(Buffer.from(new Uint8Array(result.audio)).toString('base64'))
                  );
                } else if (result.transcription) {
                  console.log(`received ${result.transcription}`);
                  setSavedVoiceRecording(result.transcription);
                }
              });
            }}
          />
          <Button
            title="play recording"
            onPress={() => {
              const recording = getState().audio.recording;
              if (recording == null) {
                return;
              }
              void playPCM(recording);
            }}
          />
          <Button
            title="save recording"
            onPress={async () => {
              const result = await saveVoiceRecording(getState);
              setSavedVoiceRecording(result);
            }}
          />
        </View>
      </View>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  container: {
    flex: 1,
    // grey, so the white knob of a switch that is off stands out
    backgroundColor: '#e5e5ea',
    padding: 8,
  },
  alertLog: {
    fontFamily: Platform.OS === 'ios' ? 'Menlo' : 'monospace',
    fontSize: 11,
  },
  toggleRow: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    minHeight: 48,
    paddingVertical: 4,
  },
  buttonRow: {
    flexDirection: 'row',
    justifyContent: 'space-around',
    paddingTop: 8,
    gap: 8,
  },
});

export default App;
