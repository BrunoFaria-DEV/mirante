// Ícones Font Awesome (SVG) usados nas telas: <i class="fa-solid fa-eye"></i> vira SVG via dom.i2svg().
// Registre aqui cada ícone novo.
import { config, library, dom } from '@fortawesome/fontawesome-svg-core';
import '@fortawesome/fontawesome-svg-core/styles.css';
import {
  faBinoculars, faGauge, faList, faClockRotateLeft, faLayerGroup, faPlug, faUsers, faUserShield, faClipboardList,
  faRightFromBracket, faPlus, faPen, faTrash, faMagnifyingGlass, faKey, faCopy, faCircle, faRobot, faUser,
  faTerminal, faHourglassHalf, faCircleCheck, faCircleExclamation, faMoon, faBoxArchive, faBoxOpen, faChevronRight,
  faChevronDown, faCodeBranch, faFolder, faArrowLeft, faBolt, faComment, faDiagramProject, faMicrochip, faRotate,
} from '@fortawesome/free-solid-svg-icons';

library.add(
  faBinoculars, faGauge, faList, faClockRotateLeft, faLayerGroup, faPlug, faUsers, faUserShield, faClipboardList,
  faRightFromBracket, faPlus, faPen, faTrash, faMagnifyingGlass, faKey, faCopy, faCircle, faRobot, faUser,
  faTerminal, faHourglassHalf, faCircleCheck, faCircleExclamation, faMoon, faBoxArchive, faBoxOpen, faChevronRight,
  faChevronDown, faCodeBranch, faFolder, faArrowLeft, faBolt, faComment, faDiagramProject, faMicrochip, faRotate,
);

export function iniciarIcones() {
  config.autoAddCss = false;
  dom.watch();
}
