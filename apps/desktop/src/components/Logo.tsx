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
      <rect x="18" y="18" width="72" height="72" rx="16" fill="#1C1B1F" />
      <path
        d="M34 37L53 54L34 71"
        fill="none"
        stroke="#FFB454"
        strokeWidth="9"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
      <rect x="59" y="66" width="20" height="9" rx="4.5" fill="#F4F1EA" />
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
