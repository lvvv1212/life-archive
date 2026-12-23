// Build the same Vue app as a single file for a classroom computer without Node or a server.
import { readFile, writeFile } from 'node:fs/promises'
import { build } from 'vite'

const result = await build({
  mode: 'offline',
  build: {
    write: false,
    cssCodeSplit: false,
    modulePreload: false,
    rolldownOptions: { output: { codeSplitting: false } },
  },
})
const chunks = result.output.filter(item => item.type === 'chunk')
if (chunks.length !== 1) throw new Error('离线版本需要单个 JavaScript 文件')
const css = result.output.filter(item => item.fileName.endsWith('.css')).map(item=>item.source).join('\n')
const js = chunks[0].code.replace(/<\/script/gi, '<\\/script')
let page = '<!doctype html><html lang="zh-CN"><head><meta charset="UTF-8">' +
  '<meta name="viewport" content="width=device-width, initial-scale=1.0">' +
  '<title>LifeArchive · 离线体验</title><link rel="icon" href="/favicon.svg">' +
  '<style>'+css+'</style></head><body><div id="app"></div><script type="module">'+js+'</script></body></html>'
for (const asset of ['train.jpg','track.jpg','hotpot.jpg','coast.jpg', 'campus.jpg', 'lake.jpg', 'favicon.svg']) {
  const data = await readFile('public/' + asset)
  const type = asset.endsWith('svg') ? 'image/svg+xml' : 'image/jpeg'
  if (!page.includes('/' + asset)) throw new Error('缺少离线资源 ' + asset)
  page = page.replaceAll('/' + asset, 'data:' + type + ';base64,' + data.toString('base64'))
}
await writeFile('../LifeArchive-demo.html', page)
console.log('已生成 LifeArchive-demo.html')
