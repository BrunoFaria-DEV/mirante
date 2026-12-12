import './app.scss';
import 'bootstrap/js/dist/collapse';
import 'bootstrap/js/dist/dropdown';
import 'bootstrap/js/dist/tab';
import { iniciarIcones } from '../shared/icons.js';
import { iniciarComportamentos } from '../shared/confirmar.js';
import { montarIlhas } from '../islands/index.js';

iniciarIcones();
iniciarComportamentos();
montarIlhas();
