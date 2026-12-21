import { AlertCircle, CheckCircle2, Info, X } from 'lucide-react';

export interface NotificationState {
  type: 'success' | 'error' | 'info';
  message: string;
}

interface NotificationBannerProps {
  notification: NotificationState | null;
  onDismiss: () => void;
}

const bannerStyles = {
  success: 'border-emerald-500/30 bg-emerald-500/10 text-emerald-200',
  error: 'border-rose-500/30 bg-rose-500/10 text-rose-200',
  info: 'border-sky-500/30 bg-sky-500/10 text-sky-200',
};

export function NotificationBanner({ notification, onDismiss }: NotificationBannerProps) {
  if (!notification) {
    return null;
  }

  const Icon =
    notification.type === 'success'
      ? CheckCircle2
      : notification.type === 'error'
        ? AlertCircle
        : Info;

  return (
    <div
      role="status"
      className={`flex items-center justify-between gap-3 rounded-xl border px-4 py-3 text-sm ${bannerStyles[notification.type]}`}
    >
      <div className="flex items-center gap-2.5">
        <Icon className="h-4 w-4 shrink-0" />
        <span>{notification.message}</span>
      </div>
      <button
        type="button"
        onClick={onDismiss}
        className="rounded-md p-1 opacity-75 transition hover:opacity-100"
        aria-label="Dismiss notification"
      >
        <X className="h-4 w-4" />
      </button>
    </div>
  );
}
