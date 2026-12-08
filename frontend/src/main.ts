import './styles/app.css';
import { startApp } from './app';

const root = document.querySelector<HTMLElement>('#app');
if (root === null) throw new Error('missing #app');
startApp(root).catch(() => {
  root.innerHTML = '<p role="alert">画面の表示に失敗しました。再読み込みしてください。</p>';
});
