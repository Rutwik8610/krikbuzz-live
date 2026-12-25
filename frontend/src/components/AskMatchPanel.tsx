import { useEffect, useRef, useState, type FormEvent } from 'react';
import { Loader2, Mic, MicOff, Send, Sparkles, Volume2, VolumeX } from 'lucide-react';
import { askMatchQuestion } from '../services/aiApi';
import type { AskMatchResponse } from '../types/ai';

interface AskMatchPanelProps {
  matchId: string;
}

interface SpeechRecognitionResultItem {
  transcript: string;
}

interface SpeechRecognitionEventLike extends Event {
  results: ArrayLike<ArrayLike<SpeechRecognitionResultItem>>;
}

interface SpeechRecognitionErrorEventLike extends Event {
  error: string;
}

interface SpeechRecognitionInstance extends EventTarget {
  lang: string;
  interimResults: boolean;
  maxAlternatives: number;
  start: () => void;
  stop: () => void;
  abort: () => void;
  onresult: ((event: SpeechRecognitionEventLike) => void) | null;
  onerror: ((event: SpeechRecognitionErrorEventLike) => void) | null;
  onend: (() => void) | null;
}

type SpeechRecognitionConstructor = new () => SpeechRecognitionInstance;

function getSpeechRecognitionCtor(): SpeechRecognitionConstructor | null {
  if (typeof window === 'undefined') {
    return null;
  }
  const win = window as unknown as {
    SpeechRecognition?: SpeechRecognitionConstructor;
    webkitSpeechRecognition?: SpeechRecognitionConstructor;
  };
  return win.SpeechRecognition ?? win.webkitSpeechRecognition ?? null;
}

function isSpeechSynthesisSupported(): boolean {
  return typeof window !== 'undefined' && 'speechSynthesis' in window;
}

const SUGGESTED_QUESTIONS = [
  'Who is currently batting?',
  'How many runs are required to win?',
  'What is the current run rate?',
  'How has the current bowler performed?',
  'What happened in the last over?',
];

export function AskMatchPanel({ matchId }: AskMatchPanelProps) {
  const [question, setQuestion] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [history, setHistory] = useState<AskMatchResponse[]>([]);
  const [listening, setListening] = useState(false);
  const [autoSpeak, setAutoSpeak] = useState(false);
  const [speakingIdx, setSpeakingIdx] = useState<number | null>(null);

  const recognitionRef = useRef<SpeechRecognitionInstance | null>(null);
  const speechRecognitionSupported = getSpeechRecognitionCtor() !== null;
  const ttsSupported = isSpeechSynthesisSupported();

  const stopSpeaking = () => {
    if (ttsSupported) {
      window.speechSynthesis.cancel();
    }
    setSpeakingIdx(null);
  };

  const speakText = (text: string, idx: number) => {
    if (!ttsSupported) return;
    window.speechSynthesis.cancel();
    const utterance = new SpeechSynthesisUtterance(text);
    utterance.lang = 'en-US';
    utterance.rate = 1.0;
    utterance.onend = () => setSpeakingIdx(null);
    utterance.onerror = () => setSpeakingIdx(null);
    setSpeakingIdx(idx);
    window.speechSynthesis.speak(utterance);
  };

  useEffect(() => {
    return () => {
      recognitionRef.current?.abort();
      if (isSpeechSynthesisSupported()) {
        window.speechSynthesis.cancel();
      }
    };
  }, []);

  const submitQuestion = async (rawQuestion: string) => {
    const trimmed = rawQuestion.trim();
    if (trimmed.length < 3) {
      setError('Please enter a question of at least 3 characters.');
      return;
    }

    setError(null);
    setLoading(true);
    try {
      const response = await askMatchQuestion(matchId, trimmed);
      setHistory((prev) => [response, ...prev]);
      setQuestion('');
      if (autoSpeak && ttsSupported) {
        speakText(response.answer, 0);
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to get an AI response.');
    } finally {
      setLoading(false);
    }
  };

  const handleToggleVoiceInput = () => {
    const Ctor = getSpeechRecognitionCtor();
    if (!Ctor) {
      setError('Voice input (SpeechRecognition) is not supported in this browser.');
      return;
    }

    if (listening) {
      recognitionRef.current?.stop();
      setListening(false);
      return;
    }

    setError(null);
    const recognition = new Ctor();
    recognition.lang = 'en-US';
    recognition.interimResults = false;
    recognition.maxAlternatives = 1;

    recognition.onresult = (event) => {
      const transcript = event.results?.[0]?.[0]?.transcript?.trim() ?? '';
      setListening(false);
      if (transcript.length >= 3) {
        setQuestion(transcript);
        void submitQuestion(transcript);
      } else {
        setError('Could not hear a complete question. Please try again.');
      }
    };

    recognition.onerror = (event) => {
      setListening(false);
      if (event.error === 'not-allowed' || event.error === 'service-not-allowed') {
        setError('Microphone permission denied. Please allow microphone access to use voice input.');
      } else if (event.error === 'no-speech') {
        setError('No speech detected. Please speak clearly and try again.');
      } else {
        setError(`Voice recognition error: ${event.error}`);
      }
    };

    recognition.onend = () => {
      setListening(false);
    };

    recognitionRef.current = recognition;
    try {
      recognition.start();
      setListening(true);
    } catch {
      setListening(false);
      setError('Unable to start microphone. Please check browser permissions.');
    }
  };

  const handleSubmit = (event: FormEvent) => {
    event.preventDefault();
    void submitQuestion(question);
  };

  return (
    <section className="space-y-4 rounded-xl border border-slate-800 bg-slate-950/50 p-4 sm:p-5">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2">
          <Sparkles className="h-4 w-4 text-emerald-400" />
          <h4 className="text-sm font-semibold text-white">Ask the Match (AI Analyst)</h4>
        </div>
        <div className="flex items-center gap-2">
          {ttsSupported && (
            <button
              type="button"
              onClick={() => {
                if (autoSpeak) {
                  stopSpeaking();
                }
                setAutoSpeak((prev) => !prev);
              }}
              aria-pressed={autoSpeak}
              className={`inline-flex items-center gap-1 rounded-full border px-2.5 py-1 text-[11px] font-medium transition ${
                autoSpeak
                  ? 'border-emerald-500/40 bg-emerald-500/15 text-emerald-300'
                  : 'border-slate-800 bg-slate-900 text-slate-400 hover:text-slate-200'
              }`}
            >
              {autoSpeak ? <Volume2 className="h-3 w-3" /> : <VolumeX className="h-3 w-3" />}
              {autoSpeak ? 'Voice Replies On' : 'Voice Replies Off'}
            </button>
          )}
          <span className="text-[11px] text-slate-400">
            Grounded in live MongoDB match &amp; ball records
          </span>
        </div>
      </div>

      <div className="flex flex-wrap gap-2">
        {SUGGESTED_QUESTIONS.map((q) => (
          <button
            key={q}
            type="button"
            disabled={loading}
            onClick={() => void submitQuestion(q)}
            className="rounded-full border border-slate-800 bg-slate-900 px-3 py-1 text-xs text-slate-300 transition hover:border-emerald-500/40 hover:text-emerald-300 disabled:opacity-50"
          >
            {q}
          </button>
        ))}
      </div>

      <form onSubmit={handleSubmit} className="flex gap-2">
        <input
          type="text"
          minLength={3}
          maxLength={300}
          value={question}
          onChange={(e) => setQuestion(e.target.value)}
          placeholder={
            listening ? 'Listening... speak your match question' : 'Ask anything about this match...'
          }
          className="min-w-0 flex-1 rounded-xl border border-slate-700 bg-slate-950 px-3.5 py-2 text-xs text-white placeholder-slate-500 focus:border-emerald-500 focus:outline-none sm:text-sm"
        />
        <button
          type="button"
          onClick={handleToggleVoiceInput}
          disabled={loading || !speechRecognitionSupported}
          aria-label={listening ? 'Stop voice input' : 'Ask by voice'}
          title={
            speechRecognitionSupported
              ? listening
                ? 'Stop listening'
                : 'Ask by voice'
              : 'Voice input not supported in this browser'
          }
          className={`inline-flex shrink-0 items-center justify-center rounded-xl border px-3 py-2 text-xs font-semibold transition disabled:opacity-40 ${
            listening
              ? 'border-rose-500/60 bg-rose-500/20 text-rose-300 animate-pulse'
              : 'border-slate-700 bg-slate-900 text-slate-200 hover:border-emerald-500/50 hover:text-emerald-300'
          }`}
        >
          {listening ? <MicOff className="h-4 w-4" /> : <Mic className="h-4 w-4" />}
        </button>
        <button
          type="submit"
          disabled={loading || question.trim().length < 3}
          className="inline-flex shrink-0 items-center gap-1.5 rounded-xl bg-emerald-500 px-4 py-2 text-xs font-semibold text-slate-950 transition hover:bg-emerald-400 disabled:opacity-50"
        >
          {loading ? <Loader2 className="h-3.5 w-3.5 animate-spin" /> : <Send className="h-3.5 w-3.5" />}
          Ask
        </button>
      </form>

      {error && (
        <div role="alert" className="rounded-xl border border-rose-500/30 bg-rose-500/10 px-4 py-3 text-xs text-rose-200 sm:text-sm">
          {error}
        </div>
      )}

      {loading && (
        <div className="flex items-center justify-center rounded-xl border border-slate-800 bg-slate-900/50 py-6 text-xs text-slate-300">
          <Loader2 className="mr-2 h-4 w-4 animate-spin text-emerald-400" />
          Analyzing match records...
        </div>
      )}

      {history.length === 0 && !loading ? (
        <p className="py-4 text-center text-xs text-slate-500">
          Pick a suggested question above, type, or use the mic to ask about this match.
        </p>
      ) : (
        <div className="max-h-72 space-y-3 overflow-y-auto pr-1">
          {history.map((item, idx) => (
            <article
              key={`${item.answeredAt}-${idx}`}
              className="rounded-xl border border-slate-800 bg-slate-900/70 p-4 text-xs sm:text-sm"
            >
              <div className="flex flex-wrap items-center justify-between gap-2">
                <p className="font-semibold text-emerald-300">Q: {item.question}</p>
                <div className="flex items-center gap-2">
                  {ttsSupported && (
                    <button
                      type="button"
                      onClick={() =>
                        speakingIdx === idx ? stopSpeaking() : speakText(item.answer, idx)
                      }
                      className="inline-flex items-center gap-1 rounded bg-slate-800 px-2 py-0.5 text-[10px] font-medium text-slate-200 transition hover:bg-slate-700"
                    >
                      {speakingIdx === idx ? (
                        <>
                          <VolumeX className="h-3 w-3 text-rose-400" />
                          Stop
                        </>
                      ) : (
                        <>
                          <Volume2 className="h-3 w-3 text-emerald-400" />
                          Listen
                        </>
                      )}
                    </button>
                  )}
                  <span className="rounded bg-slate-800 px-2 py-0.5 text-[10px] text-slate-400">
                    {item.provider} • {item.model}
                  </span>
                </div>
              </div>
              <p className="mt-2 whitespace-pre-line leading-relaxed text-slate-200">
                {item.answer}
              </p>
            </article>
          ))}
        </div>
      )}
    </section>
  );
}
