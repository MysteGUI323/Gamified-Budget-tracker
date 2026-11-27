import fs from 'node:fs';
import path from 'node:path';
import express from 'express';
import type { Request, Response } from 'express';
import { GoogleGenAI, ThinkingLevel, Type } from '@google/genai';

interface IncomingChatMessage {
  role: 'user' | 'assistant';
  text: string;
}

interface GroundingSource {
  title: string;
  uri: string;
}

class ApiHttpError extends Error {
  status: number;

  constructor(status: number, message: string) {
    super(message);
    this.status = status;
  }
}

const PORT = Number(process.env.PORT) || 3000;
const IS_DEV =
  process.argv.includes('--dev') || process.env.NODE_ENV === 'development';

const CHAT_MODEL = 'gemini-4-hydrogen';
const FAST_MODEL = 'gemini-3.1-flash-lite';

const BASE_SYSTEM_INSTRUCTION = [
  'You are a practical, encouraging Student Budget Advisor inside the Student Budget Tracker app.',
  'Your role is to give clear, actionable, student-friendly financial, budgeting, saving, and everyday spending advice.',
  'All amounts in the app are in Philippine Pesos (₱) unless the user specifies another currency.',
  'Keep advice concise, realistic for students, and formatted with short bullet points or numbered steps when helpful.',
  'Reference the user budget snapshot when answering personal spending or savings questions.',
  'When Web Search grounding is enabled and up-to-date prices, rates, student discounts, scholarships, or current facts are relevant, rely on the grounded web results rather than guessing.',
  'Never ask the user to enter API keys, passwords, or sensitive credentials.',
].join(' ');

function getGeminiClient(): GoogleGenAI {
  const apiKey = process.env.GEMINI_API_KEY?.trim();
  if (!apiKey) {
    throw new ApiHttpError(
      503,
      'Gemini API key is not configured yet. Please check Settings > Secrets.'
    );
  }
  return new GoogleGenAI({
    apiKey,
    httpOptions: {
      headers: {
        'User-Agent': 'aistudio-build',
      },
    },
  });
}

function sanitizeSourceUrl(rawUrl: string): string | null {
  try {
    const parsed = new URL(rawUrl.trim());
    if (parsed.protocol === 'http:' || parsed.protocol === 'https:') {
      return parsed.href;
    }
    return null;
  } catch {
    return null;
  }
}

function extractGroundingSources(chunks: unknown): GroundingSource[] {
  if (!Array.isArray(chunks)) return [];
  const seen = new Set<string>();
  const sources: GroundingSource[] = [];

  for (const chunk of chunks) {
    if (!chunk || typeof chunk !== 'object') continue;
    const web = (chunk as { web?: { uri?: unknown; title?: unknown } }).web;
    if (!web || typeof web.uri !== 'string') continue;
    const safeUri = sanitizeSourceUrl(web.uri);
    if (!safeUri || seen.has(safeUri)) continue;
    seen.add(safeUri);

    const title =
      typeof web.title === 'string' && web.title.trim()
        ? web.title.trim()
        : new URL(safeUri).hostname;

    sources.push({ title, uri: safeUri });
    if (sources.length >= 6) break;
  }

  return sources;
}

function mapGeminiError(err: unknown): { status: number; message: string } {
  if (err instanceof ApiHttpError) {
    return { status: err.status, message: err.message };
  }

  const errObj = err as { status?: number; message?: string } | null;
  const rawMessage = typeof errObj?.message === 'string' ? errObj.message : '';
  const status = typeof errObj?.status === 'number' ? errObj.status : 500;

  if (
    status === 403 ||
    rawMessage.includes('PERMISSION_DENIED') ||
    rawMessage.includes('API_KEY_INVALID')
  ) {
    return {
      status: 403,
      message:
        'Unable to authenticate with Gemini. Please verify your API key in Settings > Secrets.',
    };
  }

  if (status === 429 || rawMessage.includes('RESOURCE_EXHAUSTED')) {
    return {
      status: 429,
      message:
        'Rate limit reached for Gemini requests. Please wait a moment and try again.',
    };
  }

  if (status === 404 || rawMessage.includes('NOT_FOUND')) {
    return {
      status: 404,
      message: 'The requested Gemini model is currently unavailable.',
    };
  }

  if (status === 400) {
    return {
      status: 400,
      message: 'The request could not be processed. Try rephrasing your question.',
    };
  }

  return {
    status: status >= 400 && status < 600 ? status : 500,
    message: 'Unable to reach the Gemini advisor right now. Please try again.',
  };
}

function isRetryableError(err: unknown): boolean {
  if (err instanceof ApiHttpError) return false;
  const status = (err as { status?: number } | null)?.status;
  return status === undefined || status >= 500 || status === 429;
}

async function withRetry<T>(fn: () => Promise<T>, maxRetries = 2): Promise<T> {
  let attempt = 0;
  while (true) {
    try {
      return await fn();
    } catch (err) {
      if (attempt >= maxRetries || !isRetryableError(err)) {
        throw err;
      }
      const delayMs = 400 * Math.pow(2, attempt);
      attempt += 1;
      await new Promise((resolve) => setTimeout(resolve, delayMs));
    }
  }
}

function validateMessages(raw: unknown): IncomingChatMessage[] {
  if (!Array.isArray(raw) || raw.length === 0 || raw.length > 40) {
    throw new ApiHttpError(
      400,
      'Conversation must contain between 1 and 40 messages.'
    );
  }

  const parsed: IncomingChatMessage[] = [];
  for (const item of raw) {
    if (!item || typeof item !== 'object') {
      throw new ApiHttpError(400, 'Invalid message entry.');
    }
    const candidate = item as { role?: unknown; text?: unknown };
    if (candidate.role !== 'user' && candidate.role !== 'assistant') {
      throw new ApiHttpError(400, 'Invalid message role.');
    }
    if (typeof candidate.text !== 'string') {
      throw new ApiHttpError(400, 'Message text must be a string.');
    }
    const trimmed = candidate.text.trim();
    if (!trimmed || trimmed.length > 4000) {
      throw new ApiHttpError(
        400,
        'Each message must be between 1 and 4000 characters.'
      );
    }
    parsed.push({ role: candidate.role, text: trimmed });
  }

  if (parsed[parsed.length - 1].role !== 'user') {
    throw new ApiHttpError(400, 'Latest message must come from the user.');
  }

  return parsed;
}

function buildGeminiHistory(priorMessages: IncomingChatMessage[]) {
  const normalized: { role: 'user' | 'model'; parts: [{ text: string }] }[] =
    [];

  for (const msg of priorMessages) {
    const role = msg.role === 'assistant' ? 'model' : 'user';
    // Gemini chat history should begin with a user turn
    if (normalized.length === 0 && role === 'model') {
      continue;
    }
    normalized.push({
      role,
      parts: [{ text: msg.text }],
    });
  }

  return normalized;
}

async function startServer() {
  const app = express();
  app.use(express.json({ limit: '64kb' }));

  app.post('/api/advisor/chat', async (req: Request, res: Response) => {
    try {
      const body = (req.body ?? {}) as {
        messages?: unknown;
        budgetContext?: unknown;
        useSearch?: unknown;
      };

      const messages = validateMessages(body.messages);
      const useSearch = body.useSearch !== false;
      const budgetContext =
        typeof body.budgetContext === 'string'
          ? body.budgetContext.trim().slice(0, 2000)
          : '';

      const systemInstruction = budgetContext
        ? `${BASE_SYSTEM_INSTRUCTION}\n\nCurrent User Budget Snapshot:\n${budgetContext}`
        : BASE_SYSTEM_INSTRUCTION;

      const ai = getGeminiClient();
      const prior = messages.slice(0, -1);
      const latestUserMessage = messages[messages.length - 1];
      const history = buildGeminiHistory(prior);

      const response = await withRetry(async () => {
        const chat = ai.chats.create({
          model: CHAT_MODEL,
          history,
          config: {
            systemInstruction,
            ...(useSearch ? { tools: [{ googleSearch: {} }] } : {}),
          },
        });
        return chat.sendMessage({ message: latestUserMessage.text });
      });

      const reply = (response.text ?? '').trim();
      if (!reply) {
        throw new ApiHttpError(
          502,
          'Received an empty response from the advisor. Please try again.'
        );
      }

      const chunks = response.candidates?.[0]?.groundingMetadata?.groundingChunks;
      const sources = extractGroundingSources(chunks);

      res.json({
        reply,
        sources,
        model: CHAT_MODEL,
        searchUsed: useSearch,
      });
    } catch (err) {
      const { status, message } = mapGeminiError(err);
      res.status(status).json({ error: message });
    }
  });

  app.post('/api/advisor/quick-tips', async (req: Request, res: Response) => {
    try {
      const body = (req.body ?? {}) as { budgetContext?: unknown };
      const budgetContext =
        typeof body.budgetContext === 'string'
          ? body.budgetContext.trim().slice(0, 2000)
          : '';

      const ai = getGeminiClient();

      const response = await withRetry(async () =>
        ai.models.generateContent({
          model: FAST_MODEL,
          contents: budgetContext
            ? `Review this student's current budget snapshot and provide a 1-sentence status summary plus 3 short, specific, actionable money tips:\n\n${budgetContext}`
            : 'Provide a 1-sentence welcome summary and 3 short, practical student budgeting tips in Philippine Pesos (₱).',
          config: {
            systemInstruction:
              'You are a concise Student Budget Coach. Keep tips short (1-2 sentences each), practical, and tailored to the user numbers.',
            thinkingConfig: { thinkingLevel: ThinkingLevel.MINIMAL },
            responseMimeType: 'application/json',
            responseSchema: {
              type: Type.OBJECT,
              properties: {
                summary: {
                  type: Type.STRING,
                  description: 'One concise sentence summarizing the budget state.',
                },
                tips: {
                  type: Type.ARRAY,
                  items: { type: Type.STRING },
                  description: 'Exactly 3 short actionable budgeting or saving tips.',
                },
              },
              required: ['summary', 'tips'],
            },
          },
        })
      );

      const rawJson = (response.text ?? '{}').trim();
      const parsed = JSON.parse(rawJson) as {
        summary?: unknown;
        tips?: unknown;
      };

      const summary =
        typeof parsed.summary === 'string' ? parsed.summary.trim() : '';
      const tips = Array.isArray(parsed.tips)
        ? parsed.tips
            .filter((t): t is string => typeof t === 'string' && t.trim().length > 0)
            .slice(0, 4)
        : [];

      res.json({
        summary,
        tips,
        model: FAST_MODEL,
      });
    } catch (err) {
      const { status, message } = mapGeminiError(err);
      res.status(status).json({ error: message });
    }
  });

  if (IS_DEV) {
    const { createServer: createViteServer } = await import('vite');
    const vite = await createViteServer({
      server: { middlewareMode: true, hmr: false },
      appType: 'spa',
    });
    app.use(vite.middlewares);
  } else {
    const distDir = path.resolve('dist');
    app.use(express.static(distDir));
    app.get('/{*path}', (_req: Request, res: Response) => {
      const indexFile = path.join(distDir, 'index.html');
      if (fs.existsSync(indexFile)) {
        res.sendFile(indexFile);
      } else {
        res.status(404).send('Build output not found. Run npm run build first.');
      }
    });
  }

  app.listen(PORT, '0.0.0.0', () => {
    console.log(`Student Budget Tracker server listening on http://0.0.0.0:${PORT}`);
  });
}

startServer().catch((err) => {
  console.error('Failed to start server:', err);
  process.exit(1);
});
