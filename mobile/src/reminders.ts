import * as Notifications from 'expo-notifications';
import { Platform } from 'react-native';

Notifications.setNotificationHandler({
  handleNotification: async () => ({ shouldShowBanner: true, shouldShowList: true, shouldPlaySound: true, shouldSetBadge: false }),
});

/** Replaces the scheduled notifications with one for each block still to start today. Sleep is left quiet. */
export async function remindToday(blocks: { startMin: number; activity: string; category: string }[]): Promise<number> {
  if (Platform.OS === 'android') {
    await Notifications.setNotificationChannelAsync('default', { name: 'Plan reminders', importance: Notifications.AndroidImportance.DEFAULT });
  }
  const permission = await Notifications.requestPermissionsAsync();
  if (!permission.granted) throw new Error('Notifications are not allowed for this app');
  await Notifications.cancelAllScheduledNotificationsAsync();
  const midnight = new Date();
  midnight.setHours(0, 0, 0, 0);
  let count = 0;
  for (const b of blocks) {
    const date = new Date(midnight.getTime() + b.startMin * 60_000);
    if (date.getTime() <= Date.now() || /sleep/i.test(b.category)) continue;
    await Notifications.scheduleNotificationAsync({
      content: { title: b.activity, body: b.category },
      trigger: { type: Notifications.SchedulableTriggerInputTypes.DATE, date, channelId: 'default' },
    });
    count++;
  }
  return count;
}
