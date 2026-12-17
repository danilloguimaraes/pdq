import { Outlet } from "react-router";

export function Layout() {
  return (
    <div className="pdq">
      <main>
        <Outlet />
      </main>
    </div>
  );
}
