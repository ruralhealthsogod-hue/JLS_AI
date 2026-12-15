import express from 'express'
import dotenv from 'dotenv'
import cors from 'cors'

dotenv.config()
const app = express()
app.use(cors({ origin: true }))
app.use(express.json({ limit: '2mb' }))

app.post('/api/search', async (req, res) => {
  const query = String(req.body?.query || '').trim()
  if (!query) return res.status(400).json({ error: 'Enter a search question.' })
  if (!process.env.SERPAPI_KEY) {
    return res.status(503).json({ error: 'Google search is not configured yet. Add your SerpAPI key to the .env file.' })
  }
  try {
    const url = new URL('https://serpapi.com/search.json')
    url.searchParams.set('engine', 'google')
    url.searchParams.set('q', query)
    url.searchParams.set('api_key', process.env.SERPAPI_KEY)
    url.searchParams.set('google_domain', 'google.com')
    url.searchParams.set('hl', 'en')
    url.searchParams.set('gl', 'ph')
    url.searchParams.set('num', '8')
    const response = await fetch(url)
    const data = await response.json()
    if (!response.ok || data.error) return res.status(502).json({ error: data.error || 'Search provider returned an error.' })
    const results = (data.organic_results || []).slice(0, 8).map(item => ({
      title: item.title || 'Untitled result',
      link: item.link,
      snippet: item.snippet || '',
      source: item.source || item.displayed_link || ''
    })).filter(item => item.link)
    res.json({ results, searchedAt: new Date().toISOString() })
  } catch (error) {
    res.status(500).json({ error: 'Unable to reach the Google search provider. ' + error.message })
  }
})

const port = Number(process.env.PORT || 3001)
app.listen(port, '0.0.0.0', () => console.log(`JLS research service running on http://localhost:${port}`))
