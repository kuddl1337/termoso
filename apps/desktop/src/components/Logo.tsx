import { Box, Typography } from "@mui/material";
import { tr } from "@/i18n";

export function LogoMark({ size = 32 }: { size?: number }) {
  return (
    <Box
      component="svg"
      viewBox="18 18 72 72"
      sx={{ width: size, height: size, flexShrink: 0 }}
      aria-hidden
    >
      <rect x="18" y="18" width="72" height="72" rx="16" fill="#020F01" />
      <path
        d="M31 31H77V45H61V80H47V45H31Z"
        fill="#0E5A09"
        stroke="#0E5A09"
        strokeWidth="2"
        strokeLinejoin="round"
      />
      <path
        d="M34 40L52 55L34 70"
        fill="none"
        stroke="#15D00D"
        strokeWidth="9"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
      <rect x="56" y="65" width="21" height="9" rx="4.5" fill="#CFF5CA" />
    </Box>
  );
}

export function Logo({ size = 32, showName = true }: { size?: number; showName?: boolean }) {
  return (
    <Box sx={{ display: "flex", alignItems: "center", gap: 1.25 }}>
      <LogoMark size={size} />
      {showName && (
        <Typography
          variant="h6"
          component="span"
          sx={{ fontWeight: 700, letterSpacing: "-0.02em", lineHeight: 1 }}
        >
          {tr("Termoso")}
        </Typography>
      )}
    </Box>
  );
}
