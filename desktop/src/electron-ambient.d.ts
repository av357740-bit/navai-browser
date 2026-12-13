declare module 'electron' {
  export class BrowserWindow {
    constructor(options?: Record<string, unknown>);
    loadFile(filePath: string): Promise<void>;
    on(event: string, listener: (...args: any[]) => void): this;
    once(event: string, listener: (...args: any[]) => void): this;
    maximize(): void;
    show(): void;
    setMenuBarVisibility(visible: boolean): void;
    getContentSize(): [number, number];
    isDestroyed(): boolean;
    contentView: { addChildView(view: WebContentsView): void; removeChildView(view: WebContentsView): void };
    webContents: any;
  }
  export class WebContentsView {
    constructor(options?: Record<string, unknown>);
    setVisible(visible: boolean): void;
    setBounds(rect: { x: number; y: number; width: number; height: number }): void;
    webContents: any;
  }
  export class Menu {
    static setApplicationMenu(menu: Menu | null): void;
    static buildFromTemplate(template: Array<Record<string, unknown>>): Menu;
    popup(options?: Record<string, unknown>): void;
  }
  export const powerSaveBlocker: {
    start(type: 'prevent-app-suspension' | 'prevent-display-sleep'): number;
    stop(id: number): void;
    isStarted(id: number): boolean;
  };
  export const dialog: {
    showSaveDialog(window: BrowserWindow | undefined, options: Record<string, unknown>): Promise<{ canceled: boolean; filePath?: string }>;
  };
  export const clipboard: {
    writeText(text: string): void;
    readText(): string;
  };
  export const app: any;
  export const contextBridge: any;
  export const ipcMain: any;
  export const ipcRenderer: any;
  export const session: any;
  export const shell: any;
  export class Notification {
    constructor(options?: { title?: string; body?: string });
    static isSupported(): boolean;
    on(event: string, listener: (...args: any[]) => void): this;
    show(): void;
  }
}

declare module 'ws' {
  export default class WebSocket {
    static OPEN: number;
    readyState: number;
    constructor(address: string);
    on(event: string, listener: (...args: any[]) => void): this;
    send(data: string): void;
    close(code?: number, data?: string): void;
  }
}
