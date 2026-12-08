import { ref } from 'vue';

export function useWebSearch() {
  const isWebActive = ref(true);

  const toggleState = () => {
    isWebActive.value = !isWebActive.value;
  };

  return { isWebActive, toggleState };
}
