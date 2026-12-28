import { useRef } from "react";
import { useNavigate } from "react-router-dom";
import { api } from "../app/api";
import { ErrorMessage } from "./ui";

function NotificationMenu() {
  const navigate = useNavigate();
  const menu = useRef<HTMLDetailsElement>(null);
  const { data, error } = api.useNotificationsQuery(undefined, {
    pollingInterval: 30_000,
    skipPollingIfUnfocused: true,
  });
  const [markRead] = api.useMarkReadMutation();
  const unread = data?.unread ?? 0;

  const open = (id: string, link: string, read: boolean) => {
    if (!read) markRead(id);
    if (menu.current) menu.current.open = false;
    navigate(link);
  };

  return (
    <details ref={menu} className="sm:relative">
      <summary className="cursor-pointer whitespace-nowrap rounded-md px-2 py-1.5 text-sm hover:bg-slate-100">
        Alerts{unread > 0 && (
          <span className="ml-1 rounded-full bg-red-700 px-2 py-0.5 text-white">{unread}<span className="sr-only"> unread</span></span>
        )}
      </summary>
      <div className="absolute inset-x-4 z-10 mt-2 max-h-96 sm:right-0 sm:left-auto sm:w-80 overflow-y-auto rounded-lg border border-slate-200 bg-white p-2 shadow-lg">
        <ErrorMessage error={error} />
        {data?.items.length === 0 && <p className="p-2 text-slate-600">No alerts yet.</p>}
        <ul>
          {data?.items.map(({ id, text, link, createdAt, read }) => (
            <li key={id}>
              <button type="button" onClick={() => open(id, link, read)}
                className={`w-full rounded-md px-3 py-2 text-left hover:bg-slate-50 ${read ? "text-slate-600" : "font-semibold"}`}>
                {text}
                <span className="block text-sm font-normal text-slate-600">
                  {new Date(createdAt).toLocaleString("en-IN", { dateStyle: "medium", timeStyle: "short" })}
                </span>
              </button>
            </li>
          ))}
        </ul>
      </div>
    </details>
  );
}

export default NotificationMenu;
