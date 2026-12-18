import type { LocalAutoImage } from '../types/Image';
import type { AutoText } from '../types/Text';
import { type NitroImage, NitroImageUtil } from './NitroImage';

export type AlertActionStyle = 'default' | 'destructive' | 'cancel';
type AlertDismissalReason = 'timeout' | 'user' | 'system';

export type NavigationAlertAction = {
  title: string;
  style?: AlertActionStyle;
  onPress: () => void;
};

enum AlertPriorityEnum {
  low = 0,
  medium = 1,
  high = 2,
}

export type AlertPriority = 'low' | 'medium' | 'high';

export type NavigationAlert = {
  id: number;
  title: AutoText;
  subtitle?: AutoText;
  /**
   * no remote images, alerts are not redrawn once a download finishes, see README
   */
  image?: LocalAutoImage;
  primaryAction: NavigationAlertAction;
  secondaryAction?: NavigationAlertAction;
  durationMs: number;
  onWillShow?: () => void;
  onDidDismiss?: (reason: AlertDismissalReason) => void;
  /**
   * The priority of the alert. When an alert with a higher priority is visible, and a lower priority alert is sent, the lower priority alert will not be shown.
   * However if a higher priority alert is sent and a lower priority alert is visible, the lower priority alert will be replaced by the higher priority alert.
   */
  priority: AlertPriority;
  /**
   * Show the alert as a notification while the app is not in the foreground of the car screen.
   *
   * CarPlay: returned from `mapTemplate(_:shouldShowNotificationFor:)`, CarPlay decides when
   * to show the notification. On the CarPlay Dashboard neither the alert nor the notification is
   * shown.
   *
   * Android Auto hides navigation alerts while the app is not on the car screen, e.g. while
   * another app takes the whole screen. With this set, an alert shown while the app is off the car
   * screen is additionally posted as a notification until the app is back or the alert ends:
   * title, subtitle and image only, tapping it brings the app back. An alert that was active while
   * the app was on the car screen is not posted when the app leaves it. Not covered: alerts the
   * host drops while it shows the app minimized, e.g. in the small split-screen tile, which
   * Android Auto does not report. Requires the `POST_NOTIFICATIONS` permission on Android 13+,
   * nothing is posted without it.
   */
  shouldShowNotificationWhenBackgrounded?: boolean;
};

export type NitroNavigationAlert = {
  id: number;
  title: AutoText;
  subtitle?: AutoText;
  image?: NitroImage;
  primaryAction: NavigationAlertAction;
  secondaryAction?: NavigationAlertAction;
  durationMs: number;
  onWillShow?: () => void;
  onDidDismiss?: (reason: AlertDismissalReason) => void;
  priority: number;
  shouldShowNotificationWhenBackgrounded?: boolean;
};

const convert = (alert: NavigationAlert): NitroNavigationAlert => {
  const { image, priority, ...rest } = alert;

  return {
    ...rest,
    image: NitroImageUtil.convert(image),
    priority: AlertPriorityEnum[priority],
  };
};

export const NitroAlertUtil = { convert };
