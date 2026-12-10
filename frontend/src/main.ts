import './styles/app.css';
import { startApp } from './app';
import { initTracing } from './observability/tracing';

const root = document.querySelector<HTMLElement>('#app');
if (root === null) throw new Error('missing #app');

void initTracing()
  .catch(() => false)
  .then(() => startApp(root))
  .catch(() => {
    root.innerHTML = '<p role="alert">画面の表示に失敗しました。再読み込みしてください。</p>';
  });
