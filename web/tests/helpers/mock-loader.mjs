import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath, pathToFileURL } from 'node:url'

const __dirname = path.dirname(fileURLToPath(import.meta.url))
const srcRoot = path.resolve(__dirname, '../../src')

const MOCK_MODULES = {
  'element-plus': pathToFileURL(path.resolve(__dirname, 'mock-element-plus.mjs')).href,
  '@/apis/agent': pathToFileURL(path.resolve(__dirname, 'mock-apis.mjs')).href,
  '@/apis/sessionsView': pathToFileURL(path.resolve(__dirname, 'mock-apis.mjs')).href
}

function tryResolveJsFile(basePath) {
  if (fs.existsSync(basePath) && fs.statSync(basePath).isFile()) {
    return basePath
  }
  const withJs = `${basePath}.js`
  if (fs.existsSync(withJs) && fs.statSync(withJs).isFile()) {
    return withJs
  }
  const indexJs = path.join(basePath, 'index.js')
  if (fs.existsSync(indexJs) && fs.statSync(indexJs).isFile()) {
    return indexJs
  }
  return null
}

export async function resolve(specifier, context, nextResolve) {
  if (Object.prototype.hasOwnProperty.call(MOCK_MODULES, specifier)) {
    return { url: MOCK_MODULES[specifier], shortCircuit: true }
  }
  if (specifier.startsWith('@/')) {
    const resolved = tryResolveJsFile(path.join(srcRoot, specifier.slice(2)))
    if (resolved) {
      return { url: pathToFileURL(resolved).href, shortCircuit: true }
    }
  }
  if (
    (specifier.startsWith('./') || specifier.startsWith('../')) &&
    context.parentURL?.startsWith('file:')
  ) {
    const parentDir = path.dirname(fileURLToPath(context.parentURL))
    const resolved = tryResolveJsFile(path.resolve(parentDir, specifier))
    if (resolved) {
      return { url: pathToFileURL(resolved).href, shortCircuit: true }
    }
  }
  return nextResolve(specifier, context)
}
