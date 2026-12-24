import { useEffect, useRef, useState, type FormEvent } from 'react';
import { Loader2, MessageSquare, Send, Wifi, WifiOff } from 'lucide-react';
import type { AuthUser } from '../types/auth';
import type { ChatMessage } from '../types/chat';
import type { SocketConnectionState } from '../types/match';

interface FanChatProps {
  messages: ChatMessage[];
  loading: boolean;
  error: string | null;
  socketState: SocketConnectionState;
  currentUser: AuthUser | null;
  onSendMessage: (content: string) => Promise<void>;
  onRequireLogin: () => void;
}

export function FanChat({
  messages,
  loading,
  error,
  socketState,
  currentUser,
  onSendMessage,
  onRequireLogin,
}: FanChatProps) {
  const [content, setContent] = useState('');
  const [sending, setSending] = useState(false);
  const [sendError, setSendError] = useState<string | null>(null);
  const bottomRef = useRef<HTMLDivElement | null>(null);

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
  }, [messages.length]);

  const handleSubmit = async (event: FormEvent) => {
    event.preventDefault();
    const trimmed = content.trim();
    if (!trimmed) {
      return;
    }

    setSendError(null);
    setSending(true);
    try {
      await onSendMessage(trimmed);
      setContent('');
    } catch (err) {
      setSendError(err instanceof Error ? err.message : 'Failed to send message.');
    } finally {
      setSending(false);
    }
  };

  return (
    <section className="rounded-xl border border-slate-800 bg-slate-950/50 p-4">
      <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2">
          <MessageSquare className="h-4 w-4 text-emerald-400" />
          <h4 className="text-sm font-semibold text-white">Fan Chat</h4>
        </div>
        <span
          className={`inline-flex items-center gap-1 rounded-full px-2 py-0.5 text-[11px] font-medium ring-1 ${
            socketState === 'connected'
              ? 'bg-emerald-500/10 text-emerald-300 ring-emerald-500/30'
              : socketState === 'reconnecting' || socketState === 'connecting'
                ? 'bg-amber-500/10 text-amber-300 ring-amber-500/30'
                : 'bg-slate-800 text-slate-400 ring-slate-700'
          }`}
        >
          {socketState === 'connected' ? <Wifi className="h-3 w-3" /> : <WifiOff className="h-3 w-3" />}
          {socketState === 'connected'
            ? 'Live'
            : socketState === 'reconnecting'
              ? 'Reconnecting'
              : socketState === 'connecting'
                ? 'Connecting'
                : 'Offline'}
        </span>
      </div>

      {error && (
        <div role="alert" className="mb-3 rounded-lg border border-rose-500/30 bg-rose-500/10 px-3 py-2 text-xs text-rose-200">
          {error}
        </div>
      )}

      <div className="max-h-56 space-y-2 overflow-y-auto rounded-lg border border-slate-800/80 bg-slate-900/60 p-3">
        {loading ? (
          <div className="flex items-center justify-center py-6 text-xs text-slate-400">
            <Loader2 className="mr-2 h-4 w-4 animate-spin text-emerald-400" />
            Loading chat history...
          </div>
        ) : messages.length === 0 ? (
          <p className="py-6 text-center text-xs text-slate-500">
            No messages yet. Cheer on your team!
          </p>
        ) : (
          messages.map((msg) => (
            <div key={msg.id} className="rounded-lg bg-slate-950/70 px-3 py-2 text-xs">
              <div className="flex items-center justify-between gap-2">
                <span className="font-semibold text-emerald-300">{msg.username}</span>
                <span className="text-[10px] text-slate-500">
                  {new Date(msg.createdAt).toLocaleTimeString([], {
                    hour: '2-digit',
                    minute: '2-digit',
                  })}
                </span>
              </div>
              <p className="mt-1 break-words text-slate-200">{msg.content}</p>
            </div>
          ))
        )}
        <div ref={bottomRef} />
      </div>

      {sendError && (
        <p role="alert" className="mt-2 text-xs text-rose-400">
          {sendError}
        </p>
      )}

      {currentUser ? (
        <form onSubmit={handleSubmit} className="mt-3 flex gap-2">
          <input
            type="text"
            maxLength={300}
            value={content}
            onChange={(e) => setContent(e.target.value)}
            placeholder={`Chat as ${currentUser.username}...`}
            className="min-w-0 flex-1 rounded-xl border border-slate-700 bg-slate-950 px-3 py-2 text-xs text-white placeholder-slate-500 focus:border-emerald-500 focus:outline-none sm:text-sm"
          />
          <button
            type="submit"
            disabled={sending || content.trim().length === 0}
            className="inline-flex shrink-0 items-center gap-1.5 rounded-xl bg-emerald-500 px-3.5 py-2 text-xs font-semibold text-slate-950 transition hover:bg-emerald-400 disabled:opacity-50"
          >
            {sending ? <Loader2 className="h-3.5 w-3.5 animate-spin" /> : <Send className="h-3.5 w-3.5" />}
            Send
          </button>
        </form>
      ) : (
        <div className="mt-3 flex items-center justify-between gap-2 rounded-xl border border-slate-800 bg-slate-900/60 px-3 py-2 text-xs text-slate-400">
          <span>Sign in to join the live fan chat.</span>
          <button
            type="button"
            onClick={onRequireLogin}
            className="font-semibold text-emerald-400 hover:underline"
          >
            Login
          </button>
        </div>
      )}
    </section>
  );
}
