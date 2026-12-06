// Deploy with OPENAI_API_KEY, SUPABASE_URL, and SUPABASE_ANON_KEY configured as function secrets.
// The user's JWT is forwarded to Supabase REST so database RLS remains the authority.
Deno.serve(async (request: Request) => {
  if (request.method !== 'POST') return Response.json({ error: 'Method not allowed' }, { status: 405 });
  const authorization = request.headers.get('Authorization');
  const url = Deno.env.get('SUPABASE_URL');
  const anonKey = Deno.env.get('SUPABASE_ANON_KEY');
  const openAiKey = Deno.env.get('OPENAI_API_KEY');
  if (!authorization || !url || !anonKey || !openAiKey) return Response.json({ error: 'Authentication or server configuration missing' }, { status: 401 });
  try {
    const body = await request.json();
    const question = String(body.question ?? '').trim().slice(0, 2000);
    if (!question) return Response.json({ error: 'Question is required' }, { status: 400 });
    const headers = { apikey: anonKey, Authorization: authorization };
    const accountsResponse = await fetch(`${url}/rest/v1/chart_of_accounts?select=account_code,account_name,category,current_balance&order=account_code`, { headers });
    if (!accountsResponse.ok) throw new Error('Could not read accounting data');
    const accounts = await accountsResponse.json();
    const memoryResponse = await fetch(`${url}/rest/v1/user_memories?select=key,content&order=updated_at.desc&limit=20`, { headers });
    const memories = memoryResponse.ok ? await memoryResponse.json() : [];
    const llmResponse = await fetch('https://api.openai.com/v1/chat/completions', {
      method: 'POST', headers: { Authorization: `Bearer ${openAiKey}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({ model: 'gpt-4o-mini', temperature: 0.2, messages: [
        { role: 'system', content: `أنت مساعد محاسبي. أجب بالعربية اعتماداً على بيانات الحسابات المقدمة فقط. لا تختلق أرقاماً أو تدعي تنفيذ معاملات. اطلب توضيحاً إذا كانت البيانات لا تجيب السؤال.\nالحسابات: ${JSON.stringify(accounts)}\nالذاكرة المعتمدة: ${JSON.stringify(memories)}` },
        { role: 'user', content: question },
      ] }),
    });
    if (!llmResponse.ok) throw new Error('Accounting assistant is unavailable');
    const llm = await llmResponse.json();
    return Response.json({ answer: llm.choices?.[0]?.message?.content ?? 'لم أتمكن من تكوين إجابة.' });
  } catch (error) {
    console.error('accounting-assistant failed', error);
    return Response.json({ error: 'تعذر الإجابة الآن، حاول لاحقاً.' }, { status: 502 });
  }
});
