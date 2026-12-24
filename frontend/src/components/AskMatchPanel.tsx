import { useState, type FormEvent } from 'react';
import { Loader2, Send, Sparkles } from 'lucide-react';
import { askMatchQuestion } from '../services/aiApi';
import type { AskMatchResponse } from '../types/ai';

interface AskMatchPanelProps {
  matchId: string;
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
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to get an AI response.');
    } finally {
      setLoading(false);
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
        <span className="text-[11px] text-slate-400">
          Grounded in live MongoDB match &amp; ball records
        </span>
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
          placeholder="Ask anything about this match..."
          className="min-w-0 flex-1 rounded-xl border border-slate-700 bg-slate-950 px-3.5 py-2 text-xs text-white placeholder-slate-500 focus:border-emerald-500 focus:outline-none sm:text-sm"
        />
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
          Pick a suggested question above or ask your own to analyze this match.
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
                <span className="rounded bg-slate-800 px-2 py-0.5 text-[10px] text-slate-400">
                  {item.provider} • {item.model}
                </span>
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
