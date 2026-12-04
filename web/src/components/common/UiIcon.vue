<script setup>
defineProps({ name: { type: String, default: 'task' } })
const paths = {
  home: 'm3 10 9-7 9 7M5 9v11h5v-6h4v6h5V9',
  skill: 'M7 4h10l4 4v12H3V8l4-4Zm0 0v5h10V4M7 14h10M7 17h7',
  server: 'M4 3h16v7H4zM4 14h16v7H4zM8 6h.01M8 17h.01M12 6h5M12 17h5',
  agents: 'M8 3h8v6H8zM3 15h6v6H3zM15 15h6v6h-6zM12 9v3M6 15v-3h12v3',
  task: 'M3 6h7l2 2h9v12H3zM3 6V4h7l2 2',
  relation: 'M12 9V4M9 12H4M15 12h5M12 15v5M9 9l-4-4M15 15l4 4M15 9l4-4M9 15l-4 4M9 9h6v6H9z',
  history: 'M4 5v5h5M4 10a8 8 0 1 1 0 5M12 7v5l3 2',
  search: 'M10 3a7 7 0 1 0 0 14 7 7 0 0 0 0-14Zm5 12 6 6',
  chevron: 'm8 4 8 8-8 8',
  collapse: 'm14 4-8 8 8 8M20 4l-8 8 8 8',
  arrow: 'M12 20V4m-7 7 7-7 7 7',
  settings: 'm9 3-1 3-3 1-2 3 2 3 3 1 1 3h6l1-3 3-1 2-3-2-3-3-1-1-3H9Zm3 5a3 3 0 1 0 0 6 3 3 0 0 0 0-6Z',
  download: 'M12 3v12m-5-5 5 5 5-5M4 16v5h16v-5',
  report: 'M5 3h10l4 4v14H5zM14 3v5h5M8 12h8M8 16h8',
  spark: 'm12 2 3 7 7 3-7 3-3 7-3-7-7-3 7-3 3-7Z',
  building: 'M3 21V3h10v18M13 9h8v12M6 7h4M6 11h4M6 15h4M16 13h2M16 17h2M7 21v-3h3v3',
  shield: 'm12 3 9 4v6c0 4-9 8-9 8s-9-4-9-8V7l9-4Zm-4 9 3 3 5-6',
  plus: 'M12 4v16M4 12h16',
  external: 'M7 17 17 7M7 7h10v10',
}
</script>

<template>
  <svg class="ui-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path :d="paths[name] || paths.task" /></svg>
</template>
